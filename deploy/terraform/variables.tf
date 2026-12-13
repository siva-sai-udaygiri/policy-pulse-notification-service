variable "aws_region" {
  type    = string
  default = "us-east-1"
}
variable "aws_account_id" {
  type        = string
  description = "Intended AWS account; provider initialization refuses any other account."
  validation {
    condition     = can(regex("^[0-9]{12}$", var.aws_account_id))
    error_message = "Supply the intended 12-digit AWS account ID."
  }
}
variable "environment" {
  type = string
  validation {
    condition     = can(regex("^[a-z][a-z0-9-]{1,15}$", var.environment))
    error_message = "Use a short lowercase environment identifier."
  }
}
variable "vpc_id" {
  type = string
}
variable "private_subnet_ids" {
  type = list(string)
  validation {
    condition     = length(var.private_subnet_ids) >= 2
    error_message = "Supply private subnets in at least two availability zones."
  }
}
variable "cluster_admin_role_arn" {
  type        = string
  description = "Existing operator IAM role for initial namespace/RBAC setup and infrastructure administration."
}
variable "runner_security_group_id" {
  type        = string
  description = "Existing VPC-connected operator/self-hosted runner SG allowed to reach the private EKS API."
}
variable "kubernetes_version" {
  type        = string
  description = "Choose a region-supported standard-support EKS version deliberately."
  default     = "1.36"
}
variable "node_instance_types" {
  type    = list(string)
  default = ["t3.large"]
}
variable "node_desired_size" {
  type    = number
  default = 2
}
variable "node_max_size" {
  type    = number
  default = 4
}
variable "db_instance_class" {
  type    = string
  default = "db.t4g.small"
}
variable "postgres_version" {
  type    = string
  default = "16"
}
variable "database_multi_az" {
  type    = bool
  default = true
}
variable "documents_bucket_name" {
  type        = string
  description = "Globally unique private S3 bucket name."
}
variable "github_oidc_provider_arn" {
  type        = string
  default     = null
  nullable    = true
  description = "Existing GitHub Actions IAM OIDC provider ARN; this module never creates an account-global duplicate."
}
variable "github_publish_subjects" {
  type        = map(string)
  default     = {}
  description = "Optional service => exact GitHub OIDC sub for the image-publish environment. Account for immutable repository-ID subjects."
  validation {
    condition = alltrue([
      for service, subject in var.github_publish_subjects :
      contains(["policy-api", "billing-service", "customer-service", "notification-service", "ui"], service) &&
      startswith(subject, "repo:") && !strcontains(subject, "*") && endswith(subject, ":environment:image-publish")
    ])
    error_message = "Use a known service key and exact environment:image-publish subject without wildcards."
  }
}
variable "github_deploy_subject" {
  type        = string
  default     = null
  nullable    = true
  description = "Exact Notification repository OIDC sub for the deployment environment."
  validation {
    condition     = var.github_deploy_subject == null ? true : startswith(var.github_deploy_subject, "repo:") && !strcontains(var.github_deploy_subject, "*") && endswith(var.github_deploy_subject, ":environment:deployment")
    error_message = "Use an exact repo subject ending in :environment:deployment."
  }
}
