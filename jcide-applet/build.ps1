param([string]$CardKit = 'C:\JavaCardKit')
$ErrorActionPreference = 'Stop'
$scriptRoot = $PSScriptRoot
$sdk = Join-Path $CardKit 'SDK/Tools/JCIDE/lib/java_card_kit/2_2_2'
$java = Join-Path $CardKit 'JDK/bin/java.exe'
$javac = Join-Path $CardKit 'JDK/bin/javac.exe'
$classes = Join-Path $scriptRoot 'build/classes'
$output = Join-Path $scriptRoot 'build'
New-Item -ItemType Directory -Force $classes | Out-Null
& $javac -encoding UTF-8 -source 1.3 -target 1.1 -classpath (Join-Path $sdk 'lib/api.jar') -d $classes (Join-Path $scriptRoot 'LockerCardApplet.java') (Join-Path $scriptRoot 'CardVault.java') (Join-Path $scriptRoot 'CardIdentity.java') (Join-Path $scriptRoot 'CardHmac.java')
if ($LASTEXITCODE -ne 0) { throw 'Applet compilation failed.' }
& $java -classpath (Join-Path $sdk 'lib/converter.jar') com.sun.javacard.converter.Converter -classdir $classes -exportpath (Join-Path $sdk 'export_files/api_export_files') -applet '0xF0:0x01:0x02:0x03:0x04:0x05:0x06:0x00' locker.LockerCardApplet -d $output -out CAP EXP JCA locker '0xF0:0x01:0x02:0x03:0x04:0x05:0x06' 1.0
if ($LASTEXITCODE -ne 0) { throw 'CAP conversion failed.' }
Write-Output "Built applet: $output/locker/javacard/locker.cap"
