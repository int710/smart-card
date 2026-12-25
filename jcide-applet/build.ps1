param([string]$CardKit = 'C:\JavaCardKit')
$ErrorActionPreference = 'Stop'
$scriptRoot = $PSScriptRoot
$sdk = Join-Path $CardKit 'SDK/Tools/JCIDE/lib/java_card_kit/2_2_2'
$java = Join-Path $CardKit 'JDK/bin/java.exe'
$javac = Join-Path $CardKit 'JDK/bin/javac.exe'
$classes = Join-Path $scriptRoot 'build/classes'
$output = Join-Path $scriptRoot 'build'
New-Item -ItemType Directory -Force $classes | Out-Null
$sources = Get-ChildItem -LiteralPath (Join-Path $scriptRoot 'src/main/java/locker') -Filter '*.java' | ForEach-Object { $_.FullName }
& $javac -encoding UTF-8 -source 1.3 -target 1.1 -classpath (Join-Path $sdk 'lib/api.jar') -d $classes @sources
if ($LASTEXITCODE -ne 0) { throw 'Applet compilation failed.' }
& $java -classpath (Join-Path $sdk 'lib/converter.jar') com.sun.javacard.converter.Converter -classdir $classes -exportpath (Join-Path $sdk 'export_files/api_export_files') -applet '0x11:0x22:0x33:0x44:0x55:0x66:0x77:0x88' locker.LockerCardApplet -d $output -out CAP EXP JCA locker '0x11:0x22:0x33:0x44:0x55:0x66:0x77' 1.0
if ($LASTEXITCODE -ne 0) { throw 'CAP conversion failed.' }
Write-Output "Built applet: $output/locker/javacard/locker.cap"
