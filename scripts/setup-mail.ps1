<#
.SYNOPSIS
  Sends the e-mails of the local stack to a real inbox instead of Mailpit.

.DESCRIPTION
  Asks for a mail account and its app password, writes them to .env (git-ignored, never committed)
  and restarts the backend. Run it from the repository root:  .\scripts\setup-mail.ps1

  Use an APP PASSWORD, not your normal password:
    Gmail:    Google account > Security > 2-Step Verification > App passwords
    Outlook:  account.microsoft.com > Security > Advanced security options > App passwords
  To go back to Mailpit (http://localhost:8025), delete the MAIL_* lines from .env and run
  docker compose up -d backend.
#>
$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)

Write-Host "1) Gmail   2) Outlook / Hotmail   3) Another SMTP server"
$choice = Read-Host "Provider"
switch ($choice) {
    '1' { $mailHost = 'smtp.gmail.com' }
    '2' { $mailHost = 'smtp-mail.outlook.com' }
    '3' { $mailHost = Read-Host "SMTP host" }
    default { throw "Choose 1, 2 or 3" }
}
$port = if ($choice -eq '3') { Read-Host "Port (587 for STARTTLS)" } else { '587' }
$user = Read-Host "E-mail address (it is also the sender)"
$secure = Read-Host "App password" -AsSecureString
$password = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto(
    [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure))
$password = $password -replace '\s', ''   # Google shows app passwords in groups of four

$kept = @()
if (Test-Path .env) { $kept = Get-Content .env | Where-Object { $_ -notmatch '^\s*MAIL_' } }
$lines = $kept + @(
    "MAIL_HOST=$mailHost",
    "MAIL_PORT=$port",
    "MAIL_USER=$user",
    "MAIL_PASSWORD=$password",
    "MAIL_AUTH=true",
    "MAIL_STARTTLS=true",
    "MAIL_FROM=Sala Q <$user>"
)
# UTF-8 without BOM, so Docker Compose reads the first line correctly.
[System.IO.File]::WriteAllLines((Join-Path (Get-Location) '.env'), $lines, (New-Object System.Text.UTF8Encoding($false)))
Write-Host ".env written (git-ignored)."

docker compose up -d backend
Write-Host "Done. Try 'Forgot password' with one of your accounts and check your inbox (and spam)."
Write-Host "If nothing arrives, run: docker compose logs backend --tail 50   and look for 'Could not send'."
