Set-Location -Path microservices/audit-service
mvn test -am > mvn-test.log 2>&1
$exit = $LASTEXITCODE
Get-Content mvn-test.log -Tail 30
exit $exit
