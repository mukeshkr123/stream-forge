# Stream Forge

## CI/CD

GitHub Actions runs `./mvnw --batch-mode --no-transfer-progress verify` with Java 21 on pull requests targeting `master` and on pushes to `master`. The GitHub-hosted runner provides Docker for the PostgreSQL integration tests. After a successful `master` build, the workflow packages the tested Identity Service JAR into a container and pushes it to private Amazon ECR with the full commit SHA as its tag.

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
