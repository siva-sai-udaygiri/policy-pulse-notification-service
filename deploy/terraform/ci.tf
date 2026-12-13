# The account-level GitHub OIDC provider is an explicit existing dependency.
# Exact subject conditions support both classic and immutable-ID GitHub subjects.
data "aws_iam_policy_document" "publish_trust" {
  for_each = var.github_publish_subjects
  statement {
    actions = ["sts:AssumeRoleWithWebIdentity"]
    principals {
      type        = "Federated"
      identifiers = [var.github_oidc_provider_arn]
    }
    condition {
      test     = "StringEquals"
      variable = "token.actions.githubusercontent.com:aud"
      values   = ["sts.amazonaws.com"]
    }
    condition {
      test     = "StringEquals"
      variable = "token.actions.githubusercontent.com:sub"
      values   = [each.value]
    }
  }
}
resource "aws_iam_role" "publish" {
  for_each           = var.github_publish_subjects
  name               = "${local.name}-publish-${each.key}"
  assume_role_policy = data.aws_iam_policy_document.publish_trust[each.key].json
  lifecycle {
    precondition {
      condition     = var.github_oidc_provider_arn != null
      error_message = "Publishing subjects require an existing GitHub OIDC provider ARN."
    }
  }
}
resource "aws_iam_role_policy" "publish" {
  for_each = var.github_publish_subjects
  role     = aws_iam_role.publish[each.key].id
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      { Effect = "Allow", Action = ["ecr:GetAuthorizationToken"], Resource = "*" },
      {
        Effect   = "Allow",
        Action   = ["ecr:BatchCheckLayerAvailability", "ecr:InitiateLayerUpload", "ecr:UploadLayerPart", "ecr:CompleteLayerUpload", "ecr:PutImage", "ecr:BatchGetImage", "ecr:GetDownloadUrlForLayer", "ecr:DescribeImages"],
        Resource = aws_ecr_repository.service[each.key].arn
      }
    ]
  })
}
data "aws_iam_policy_document" "deploy_trust" {
  count = var.github_deploy_subject == null ? 0 : 1
  statement {
    actions = ["sts:AssumeRoleWithWebIdentity"]
    principals {
      type        = "Federated"
      identifiers = [var.github_oidc_provider_arn]
    }
    condition {
      test     = "StringEquals"
      variable = "token.actions.githubusercontent.com:aud"
      values   = ["sts.amazonaws.com"]
    }
    condition {
      test     = "StringEquals"
      variable = "token.actions.githubusercontent.com:sub"
      values   = [var.github_deploy_subject]
    }
  }
}
resource "aws_iam_role" "deploy" {
  count              = var.github_deploy_subject == null ? 0 : 1
  name               = "${local.name}-deploy"
  assume_role_policy = data.aws_iam_policy_document.deploy_trust[0].json
  lifecycle {
    precondition {
      condition     = var.github_oidc_provider_arn != null
      error_message = "The deployment subject requires an existing GitHub OIDC provider ARN."
    }
  }
}
resource "aws_iam_role_policy" "deploy" {
  count = var.github_deploy_subject == null ? 0 : 1
  role  = aws_iam_role.deploy[0].id
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect = "Allow", Action = ["eks:DescribeCluster"], Resource = aws_eks_cluster.app.arn
    }]
  })
}
resource "aws_eks_access_entry" "deploy" {
  count         = var.github_deploy_subject == null ? 0 : 1
  cluster_name  = aws_eks_cluster.app.name
  principal_arn = aws_iam_role.deploy[0].arn
  type          = "STANDARD"
}
resource "aws_eks_access_policy_association" "deploy" {
  count         = var.github_deploy_subject == null ? 0 : 1
  cluster_name  = aws_eks_cluster.app.name
  principal_arn = aws_eks_access_entry.deploy[0].principal_arn
  policy_arn    = "arn:${data.aws_partition.current.partition}:eks::aws:cluster-access-policy/AmazonEKSEditPolicy"
  access_scope {
    type       = "namespace"
    namespaces = [local.namespace]
  }
}

