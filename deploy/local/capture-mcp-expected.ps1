# Capture only the fields deliberately exposed by MCP. No names, contacts, document keys or provider data.
$ErrorActionPreference = 'Stop'
$baseline = Get-Content -Raw -LiteralPath (Join-Path $PSScriptRoot 'results\smoke-result.json') | ConvertFrom-Json
$policyId = [long]$baseline.policyId
$paymentId = [long]$baseline.paymentId
$customerId = [long]$baseline.customerId
$notificationId = [long]$baseline.notificationIds[0]
if (@($policyId,$paymentId,$customerId,$notificationId | Where-Object {$_ -le 0}).Count) { throw 'Baseline IDs must be positive' }
$specs = @(
    @('policySummary','policy','policy_app','policypulse','policy',
      "SELECT json_build_object('id',id,'status',status,'premium',premium,'hasDocument',document_key IS NOT NULL,'createdAt',created_at,'updatedAt',updated_at) FROM policy WHERE id=$policyId"),
    @('paymentSummary','billing','billing_app','policypulse_billing','premium_payment',
      "SELECT json_build_object('id',id,'policyId',policy_id,'amount',amount,'dueDate',due_date,'status',status,'retryCount',retry_count,'createdAt',created_at,'updatedAt',updated_at) FROM premium_payment WHERE id=$paymentId"),
    @('customerSummary','customer','customer_app','policypulse_customer','customer',
      "SELECT json_build_object('id',c.id::text,'status',c.status,'preferences',CASE WHEN p.id IS NULL THEN NULL ELSE json_build_object('emailNotifications',p.email_notifications,'smsNotifications',p.sms_notifications,'preferredLanguage',p.preferred_language) END) FROM customer c LEFT JOIN customer_preference p ON p.customer_id=c.id WHERE c.id=$customerId"),
    @('notificationStatus','notification','notification_app','policypulse_notification','notification',
      "SELECT json_build_object('id',id,'customerId',customer_id,'notificationType',notification_type,'channel',channel,'status',status,'retryCount',retry_count,'sentAt',sent_at,'nextAttemptAt',next_attempt_at) FROM notification WHERE id=$notificationId")
)
$expected = @{}
foreach ($spec in $specs) {
    $record = docker exec ('policy-pulse-local-' + $spec[1] + '-db-1') psql -U $spec[2] -d $spec[3] -Atc $spec[5]
    if ($LASTEXITCODE -ne 0 -or [string]::IsNullOrWhiteSpace($record)) { throw ('Baseline record unavailable for ' + $spec[0]) }
    $expected[$spec[0]] = $record | ConvertFrom-Json
    $count = docker exec ('policy-pulse-local-' + $spec[1] + '-db-1') psql -U $spec[2] -d $spec[3] -Atc ('SELECT count(*) FROM ' + $spec[4] + ' WHERE id=9223372036854775807')
    if ($LASTEXITCODE -ne 0 -or $count -ne '0') { throw 'Negative test ID must be absent from every database' }
}
$expected | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath (Join-Path $PSScriptRoot 'results\mcp-expected.json') -Encoding UTF8
Write-Output 'Captured four minimized database expectations; verified the negative test ID is absent. No record values printed.'
