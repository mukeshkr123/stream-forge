# Stream Forge

## CI/CD

GitHub Actions runs `./mvnw --batch-mode --no-transfer-progress verify` with Java 21 on pull requests targeting `master` and on pushes to `master`. The GitHub-hosted runner provides Docker for the PostgreSQL integration tests. After a successful `master` build, the workflow packages the tested Identity Service JAR into a container and pushes it to private Amazon ECR with the full commit SHA as its tag.

### On-demand AWS test environment

After publishing an image, CI registers an ECS task definition pinned to the ECR image digest and starts it. Flyway validates the existing migration history and applies pending migrations to the test database during Spring Boot startup. CI waits for ECS to report that the task is healthy and checks the HTTPS health endpoint before recording the verified release in SSM. A failed startup or migration fails the deploy job. Check the task's CloudWatch log stream for the error.

If a test session is already running, deployment briefly interrupts the endpoint while it replaces the task and retains the original session deadline. If the environment is idle or too close to the end of a session for a rollout, CI runs a short verification task and stops it after the health check. In GitHub Actions, run **Identity Service test environment** on `master` and select **start** to launch the last verified release for up to one hour. Select **stop** to end the session early.

Add schema changes as a new versioned SQL file under `services/identity-service/src/main/resources/db/migration`, for example `V3__add_account_field.sql` after `V2`. PR checks reject edits or deletions of existing versioned SQL files. Flyway tracks applied versions and their checksums. Use a new migration to roll a schema change forward.

The test environment uses one 0.25 vCPU, 1 GB Linux Fargate task. API Gateway routes `GET /actuator/health`, `POST /api/v1/auth/register`, and `POST /api/v1/auth/login` over a VPC Link to the task's private IP in Cloud Map. Send registration and login requests as JSON using the same HTTPS host as the health URL. The task accepts inbound traffic on port 8081 only from the VPC Link's security group. EventBridge removes the Cloud Map registration when the task stops. The task gets a temporary public IP for outbound access to ECR, AWS Systems Manager, and the external PostgreSQL server. Install the [Session Manager plugin](https://docs.aws.amazon.com/systems-manager/latest/userguide/session-manager-working-with-install-plugin.html) to use ECS Exec from your terminal.

Before the first test session, bootstrap a dedicated PostgreSQL database with the roles and grants described in [the local database initialization script](infrastructure/docker/postgres/init.sql). Create these **Standard SecureString** parameters in SSM Parameter Store in `ap-south-1`, under `/stream-forge/test/identity/`:

- `IDENTITY_DB_URL` with the external JDBC URL and the provider’s TLS settings
- `IDENTITY_DB_USER` and `IDENTITY_DB_PASSWORD` for the application role
- `IDENTITY_MIGRATION_USER` and `IDENTITY_MIGRATION_PASSWORD` for the Flyway role

The [CloudFormation template](infrastructure/aws/identity-test.yml) defines the ECS cluster, health API, service discovery, security groups, three-day log retention, and roles. `AWS_ECS_TEST_ROLE_ARN` and `ECS_TEST_CONFIG` connect the GitHub workflows to that stack. Use the `personal01` AWS profile for local administration. GitHub uses OIDC to assume a separate deployment role.

To require a successful build before merging and publish only through merges, protect `master` with a GitHub branch ruleset. Require pull requests and the **Build and test** status check, and restrict bypasses for direct pushes.

### Configure AWS and GitHub

1. Create a private ECR repository named `identity-service` in your chosen AWS region. To use another repository name, set the `ECR_REPOSITORY` GitHub Actions variable to that name.
2. In IAM, add or reuse the OIDC provider `https://token.actions.githubusercontent.com` with audience `sts.amazonaws.com`. Create a role that trusts this provider. [GitHub’s AWS OIDC setup guide](https://docs.github.com/en/actions/how-tos/secure-your-work/security-harden-deployments/oidc-in-aws)
3. Use the trust policy below, replacing `ACCOUNT_ID` and `GITHUB_OIDC_SUBJECT`. For repositories using immutable subject claims, use `repo:OWNER@OWNER_ID/REPO@REPO_ID:ref:refs/heads/master`. For repositories using the earlier format, use `repo:OWNER/REPO:ref:refs/heads/master`. [GitHub OIDC subject formats](https://docs.github.com/en/actions/reference/security/oidc#immutable-subject-claims)
4. Attach the ECR permissions policy below to the role. Substitute your region, AWS account ID, and ECR repository name. [AWS ECR push permissions](https://docs.aws.amazon.com/AmazonECR/latest/userguide/image-push-iam.html)
5. In the GitHub repository, under **Settings → Secrets and variables → Actions → Variables**, set `AWS_REGION` to the repository’s AWS region and `AWS_ROLE_ARN` to the publishing role’s ARN. GitHub exchanges its OIDC token for temporary AWS credentials during publishing.

#### IAM role trust policy

```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Principal": {
        "Federated": "arn:aws:iam::ACCOUNT_ID:oidc-provider/token.actions.githubusercontent.com"
      },
      "Action": "sts:AssumeRoleWithWebIdentity",
      "Condition": {
        "StringEquals": {
          "token.actions.githubusercontent.com:aud": "sts.amazonaws.com",
          "token.actions.githubusercontent.com:sub": "GITHUB_OIDC_SUBJECT"
        }
      }
    }
  ]
}
```

#### IAM role permissions policy

```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Action": "ecr:GetAuthorizationToken",
      "Resource": "*"
    },
    {
      "Effect": "Allow",
      "Action": [
        "ecr:BatchCheckLayerAvailability",
        "ecr:BatchGetImage",
        "ecr:CompleteLayerUpload",
        "ecr:InitiateLayerUpload",
        "ecr:PutImage",
        "ecr:UploadLayerPart"
      ],
      "Resource": "arn:aws:ecr:AWS_REGION:ACCOUNT_ID:repository/ECR_REPOSITORY"
    }
  ]
}
```
