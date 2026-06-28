@echo off
set "JAVA_HOME=C:\Program Files\Java\jdk-17"
set "PATH=%JAVA_HOME%\bin;%PATH%"
echo Using Java 17...
java -version
echo.
echo Starting Spring Boot application...
call mvnw.cmd spring-boot:run
