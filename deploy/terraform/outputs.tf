output "cluster_name" { value = aws_eks_cluster.app.name }
output "namespace" { value = local.namespace }
output "policy_service_account_role_arn" { value = aws_iam_role.policy_documents.arn }
output "documents_bucket" { value = aws_s3_bucket.documents.id }
output "ecr_repositories" {
  value = { for name, repository in aws_ecr_repository.service : name => repository.repository_url }
}
output "databases" {
  value = { for service, database in aws_db_instance.service : service => {
    host             = database.address
    port             = database.port
    database         = database.db_name
    admin_secret_arn = database.master_user_secret[0].secret_arn
  } }
  description = "Administrative bootstrap metadata; never supply the administrator login to application pods."
}
output "node_security_group_id" {
  value       = aws_eks_cluster.app.vpc_config[0].cluster_security_group_id
  description = "Allow the required broker and Redis TLS ports from this SG on externally managed infrastructure."
}
output "publish_role_arns" { value = { for service, role in aws_iam_role.publish : service => role.arn } }
output "deploy_role_arn" { value = one(aws_iam_role.deploy[*].arn) }

