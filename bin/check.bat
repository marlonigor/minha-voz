@echo off
rem Portao unico de qualidade no Windows, equivalente a bin/check.
setlocal
cd /d "%~dp0\.."

echo Checking Kotlin file length (max 500 lines)...
powershell -NoProfile -Command "$big = Get-ChildItem -Recurse -File -Filter *.kt app\src | Where-Object { (Get-Content -LiteralPath $_.FullName).Count -gt 500 }; if ($big) { $big | ForEach-Object { $_.FullName }; exit 1 }"
if %ERRORLEVEL% neq 0 (
    echo Error: Kotlin files above 500 lines.
    exit /b 1
)

echo Scanning git history for secrets...
where gitleaks >nul 2>nul
if %ERRORLEVEL% neq 0 (
    echo Error: gitleaks not found in PATH. Install it and retry.
    exit /b 1
)
gitleaks git --no-banner --redact .
if %ERRORLEVEL% neq 0 (
    echo Secret scan failed.
    exit /b %ERRORLEVEL%
)

echo Running detekt, unit tests, lint, coverage floor and debug build...
call gradlew.bat detekt test lintDebug koverVerifyDebug assembleDebug --stacktrace
if %ERRORLEVEL% neq 0 (
    echo Checks failed.
    exit /b %ERRORLEVEL%
)

echo All checks passed successfully.
exit /b 0
