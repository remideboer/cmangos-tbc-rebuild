# Run after the full Maven test reactor, in a private interactive PowerShell window.
$ErrorActionPreference = 'Stop'
$module = Join-Path $PSScriptRoot '..\..\tbc-tests'
$report = Join-Path $module 'target\surefire-reports\TEST-org.tbc.auth.SwapLabRealmTest.xml'
if (!(Test-Path -LiteralPath $report)) {
    throw 'Run mvn -f tbc-server/pom.xml test first.'
}
# Reuse the test runtime, including the reactor's local classes and test-only H2.
$suite = ([xml](Get-Content -LiteralPath $report -Raw)).testsuite
if ($suite.failures -ne '0' -or $suite.errors -ne '0' -or $suite.skipped -ne '0') {
    throw 'The isolated realm smoke test must pass before launching.'
}
$classpath = ($suite.properties.property | Where-Object name -eq 'java.class.path').value
if (!$classpath) { throw 'Missing Maven test classpath.' }
Push-Location $module
try {
    # Keep the previous in-world experiment's crash trace intact.
    $trace = Join-Path $PWD 'target\swap-login-lab.log'
    Write-Host "Live logout/login diagnostics: $trace"
    & java '-Dlogback.configurationFile=logback-swap-lab.xml' "-Dswap.trace=$trace" -cp $classpath org.tbc.auth.SwapLabRealm
    if ($LASTEXITCODE -ne 0) { throw "Lab exited with code $LASTEXITCODE." }
} finally {
    Pop-Location
}
