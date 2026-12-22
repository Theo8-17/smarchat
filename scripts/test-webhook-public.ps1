param(
    [string]$WebhookUrl = $env:TWILIO_WEBHOOK_URL,
    [string]$AuthToken = $env:TWILIO_AUTH_TOKEN
)

$ErrorActionPreference = 'Stop'
if ([string]::IsNullOrWhiteSpace($WebhookUrl) -or [string]::IsNullOrWhiteSpace($AuthToken)) {
    throw 'Définir TWILIO_WEBHOOK_URL et TWILIO_AUTH_TOKEN avant le contrôle.'
}
$uri = [Uri]$WebhookUrl
if ($uri.Scheme -ne 'https' -or $uri.Fragment) {
    throw 'URL HTTPS sans fragment requise.'
}

# Un corps sans destinataire est refusé après validation de la signature.
# Aucun message bancaire ou SMS ne doit être déclenché.
$hmac = [System.Security.Cryptography.HMACSHA1]::new([Text.Encoding]::UTF8.GetBytes($AuthToken))
try {
    $signature = [Convert]::ToBase64String($hmac.ComputeHash([Text.Encoding]::UTF8.GetBytes($WebhookUrl + 'Body')))
} finally {
    $hmac.Dispose()
}
$request = @{
    Uri = $WebhookUrl
    Method = 'POST'
    ContentType = 'application/x-www-form-urlencoded'
    Body = 'Body='
    SkipHttpErrorCheck = $true
    MaximumRedirection = 0
}
$unsigned = Invoke-WebRequest @request
if ([int]$unsigned.StatusCode -ne 403) {
    throw "Requête sans signature : HTTP $($unsigned.StatusCode), attendu 403."
}
$signed = Invoke-WebRequest @request -Headers @{ 'X-Twilio-Signature' = $signature }
if ([int]$signed.StatusCode -ne 400 -or $signed.Content -notmatch '<Response>\s*</Response>') {
    throw "Requête signée : HTTP $($signed.StatusCode), réponse XML de rejet attendue en HTTP 400."
}
Write-Output 'Webhook public accessible : signature absente refusée et signature valide acceptée.'
