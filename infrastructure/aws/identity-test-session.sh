#!/usr/bin/env bash
set -euo pipefail

operation=${1:?Specify start, stop, or deploy}
task_definition=${2:-}
release_parameter=/stream-forge/test/release/identity-task-definition
cluster=$(jq -er '.cluster' <<< "$ECS_TEST_CONFIG")
health_url=$(jq -er '.healthUrl' <<< "$ECS_TEST_CONFIG")
discovery_service=$(jq -er '.discoveryServiceId' <<< "$ECS_TEST_CONFIG")
active=$(aws ecs list-tasks --cluster "$cluster" --desired-status RUNNING --output json)
mapfile -t tasks < <(jq -r '.taskArns[]' <<< "$active")

stop_tasks() {
  local reason=$1
  if (( ${#tasks[@]} == 0 )); then
    return
  fi
  local active_task
  for active_task in "${tasks[@]}"; do
    aws ecs stop-task --cluster "$cluster" --task "$active_task" --reason "$reason" >/dev/null
  done
  aws ecs wait tasks-stopped --cluster "$cluster" --tasks "${tasks[@]}"
}

wait_for_discovery_cleanup() {
  local attempt instances
  for ((attempt = 1; attempt <= 20; attempt++)); do
    instances=$(aws servicediscovery list-instances --service-id "$discovery_service" --output json)
    if jq -e '.Instances | length == 0' <<< "$instances" >/dev/null; then
      return
    fi
    sleep 3
  done
  echo 'Cloud Map still has a stopped task registered. Check the discovery cleanup log.' >&2
  return 1
}

now=$(date +%s)
temporary=false
case "$operation" in
  stop)
    stop_tasks 'Test session ended manually'
    wait_for_discovery_cleanup
    printf 'Stopped %d test task(s).\n' "${#tasks[@]}" >> "$GITHUB_STEP_SUMMARY"
    exit 0
    ;;
  start)
    if (( ${#tasks[@]} != 0 )); then
      printf 'A test task is already running.\n\n%s\n\n[Health endpoint](%s)\n' \
        "${tasks[0]}" "$health_url" >> "$GITHUB_STEP_SUMMARY"
      exit 0
    fi
    task_definition=$(aws ssm get-parameter --name "$release_parameter" --query 'Parameter.Value' --output text)
    deadline=$((now + 3600))
    ;;
  deploy)
    : "${task_definition:?An ECS task definition revision is required for deployment}"
    if (( ${#tasks[@]} != 0 )); then
      current=$(aws ecs describe-tasks --cluster "$cluster" --tasks "${tasks[0]}" --query 'tasks[0]' --output json)
      deadline=$(jq -r '[.overrides.containerOverrides[]?.environment[]? |
        select(.name == "IDENTITY_TEST_EXPIRES_AT").value][0] // empty' <<< "$current")
      if [[ -z "$deadline" ]]; then
        started_at=$(jq -er '.startedAt // .createdAt' <<< "$current")
        deadline=$(( $(date -d "$started_at" +%s) + 3600 ))
      fi
      stop_tasks 'Replacing the test release after merge'
    else
      deadline=0
    fi
    now=$(date +%s)
    if (( deadline - now < 300 )); then
      temporary=true
      deadline=$((now + 600))
    fi
    ;;
  *)
    printf 'Unknown operation %s\n' "$operation" >&2
    exit 1
    ;;
esac

wait_for_discovery_cleanup

network=$(jq -c '{awsvpcConfiguration: {
  subnets: .subnets, securityGroups: [.securityGroup], assignPublicIp: "ENABLED"
}}' <<< "$ECS_TEST_CONFIG")
overrides=$(jq -cn --arg deadline "$deadline" '{containerOverrides: [{name: "identity-service",
  environment: [{name: "IDENTITY_TEST_EXPIRES_AT", value: $deadline}]}]}')
response=$(aws ecs run-task --cluster "$cluster" --task-definition "$task_definition" \
  --launch-type FARGATE --count 1 --enable-execute-command --network-configuration "$network" \
  --overrides "$overrides" --client-token "identity-${GITHUB_RUN_ID}-${GITHUB_RUN_ATTEMPT}")
if ! task=$(jq -er '.tasks[0].taskArn' <<< "$response"); then
  jq -c '.failures' <<< "$response" >&2
  exit 1
fi

trap 'aws ecs stop-task --cluster "$cluster" --task "$task" --reason "Test task did not become ready" >/dev/null' EXIT

for ((attempt = 1; attempt <= 36; attempt++)); do
  status=$(aws ecs describe-tasks --cluster "$cluster" --tasks "$task" --query 'tasks[0]' --output json)
  if [[ $(jq -r '.lastStatus' <<< "$status") == STOPPED ]]; then
    jq -c '{stoppedReason, containers: [.containers[] | {name, reason, exitCode}]}' <<< "$status" >&2
    exit 1
  fi
  if jq -e '.healthStatus == "HEALTHY" and any(.containers[].managedAgents[]?;
    .name == "ExecuteCommandAgent" and .lastStatus == "RUNNING")' <<< "$status" >/dev/null; then
    private_ip=$(jq -er '.containers[] | select(.name == "identity-service") |
      .networkInterfaces[0].privateIpv4Address' <<< "$status")
    break
  fi
  sleep 8
done

if [[ -z "${private_ip:-}" ]]; then
  printf 'The release did not become healthy. ECS task: %s\n' "$task" >&2
  exit 1
fi

aws servicediscovery register-instance --service-id "$discovery_service" --instance-id "${task##*/}" \
  --creator-request-id "${task##*/}" --attributes "AWS_INSTANCE_IPV4=$private_ip,AWS_INSTANCE_PORT=8081"

for ((attempt = 1; attempt <= 15; attempt++)); do
  if curl --fail --silent --max-time 6 "$health_url" | jq -e '.status == "UP"' >/dev/null; then
    break
  fi
  sleep 3
done
if (( attempt > 15 )); then
  printf 'The public health endpoint did not return UP. ECS task: %s\n' "$task" >&2
  exit 1
fi

if [[ "$operation" == deploy ]]; then
  aws ssm put-parameter --name "$release_parameter" --type String --tier Standard \
    --value "$task_definition" --overwrite >/dev/null
  printf 'Verified release %s after Flyway startup and the HTTPS health check.\n\n' \
    "$task_definition" >> "$GITHUB_STEP_SUMMARY"
fi

if [[ "$temporary" == true ]]; then
  tasks=("$task")
  stop_tasks 'Automatic deployment verification completed'
  wait_for_discovery_cleanup
  printf 'The verification task is stopped. Start a test session to use the new release.\n' >> "$GITHUB_STEP_SUMMARY"
else
  {
    printf '[HTTPS health endpoint](%s) returned UP. The session stops at %s UTC.\n\n' \
      "$health_url" "$(date -u -d "@$deadline" '+%Y-%m-%d %H:%M')"
    printf '~~~sh\naws ecs execute-command --profile personal01 --region %s --cluster %s --task %s --container identity-service --interactive --command /bin/bash\n~~~\n' \
      "$AWS_REGION" "$cluster" "$task"
  } >> "$GITHUB_STEP_SUMMARY"
fi
trap - EXIT
