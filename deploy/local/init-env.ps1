$ErrorActionPreference = 'Stop'
$targetFile = Join-Path $PSScriptRoot '.env'
function New-LocalSecret {
    $bytes = New-Object byte[] 32
    $random = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $random.GetBytes($bytes) } finally { $random.Dispose() }
    return [BitConverter]::ToString($bytes).Replace('-', '').ToLowerInvariant()
}
$names = @('POLICY_DB_PASSWORD', 'BILLING_DB_PASSWORD', 'CUSTOMER_DB_PASSWORD',
    'NOTIFICATION_DB_PASSWORD', 'LOCAL_AWS_ACCESS_KEY_ID', 'LOCAL_AWS_SECRET_ACCESS_KEY',
    'KEYCLOAK_DB_PASSWORD', 'KEYCLOAK_ADMIN_PASSWORD', 'CUSTOMER_CLIENT_SECRET',
    'NOTIFICATION_CLIENT_SECRET', 'INTELLIGENCE_CLIENT_SECRET', 'MONITORING_CLIENT_SECRET', 'POLICY_PULSE_INTELLIGENCE_TOKEN',
    'NOTIFICATION_GRPC_AUTH_TOKEN', 'LOCAL_ADMIN_PASSWORD', 'LOCAL_POLICY_MANAGER_PASSWORD',
    'LOCAL_BILLING_MANAGER_PASSWORD', 'LOCAL_SUPPORT_PASSWORD', 'LOCAL_READER_PASSWORD', 'LOCAL_UNASSIGNED_PASSWORD')
$lines = [Collections.Generic.List[string]]::new()
if (Test-Path -LiteralPath $targetFile) { $lines.AddRange([IO.File]::ReadAllLines($targetFile)) }
$added = 0
foreach ($name in $names) {
    if (-not ($lines | Where-Object { $_ -match ('^' + [Regex]::Escape($name) + '=') })) {
        $lines.Add(('{0}={1}' -f $name, (New-LocalSecret)))
        $added++
    }
}
[IO.File]::WriteAllLines($targetFile, $lines, (New-Object Text.UTF8Encoding $false))
# Limit local secret-file access to its owner and the Windows SYSTEM account.
if ($env:OS -eq 'Windows_NT') {
    $identity = [Security.Principal.WindowsIdentity]::GetCurrent().Name
    & icacls.exe $targetFile /inheritance:r /grant:r "${identity}:(F)" 'SYSTEM:(F)' | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Could not restrict .env file permissions' }
}
Write-Output "Preserved existing credentials and generated $added missing local secrets in ignored .env."
