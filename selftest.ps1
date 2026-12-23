# Builds the self-test mod and plays it in throwaway game folders: alone, and next to an instance's mods.
# Opens game windows. Real saves and settings are not touched.
param(
    [Parameter(Mandatory)][string]$Work,
    [string]$ModsFrom = "$env:APPDATA\PrismLauncher\instances\1-20-1\minecraft\mods",
    [int]$TimeoutSec = 150
)
$ErrorActionPreference = 'Stop'
$prism = "$env:APPDATA\PrismLauncher"
$lib = "$prism\libraries"
$jar = "$PSScriptRoot\build\libs\odmgear-1.1.0.jar"
& "$PSScriptRoot\build.ps1" -Source "$PSScriptRoot\src\selftest" -Name odmtest -ExtraClasspath "$PSScriptRoot\build\odmgear-1.1.0\dev.jar"
$test = "$PSScriptRoot\build\libs\odmtest.jar"

$names = foreach ($f in 'net.minecraftforge\47.4.28', 'net.minecraft\1.20.1', 'org.lwjgl3\3.3.1') {
    (Get-Content "$prism\meta\$f.json" -Raw | ConvertFrom-Json).libraries.name
}
$seen = @{}
$cp = foreach ($n in $names) {
    $p = $n.Split(':')
    if ($n -match 'linux|macos|arm64|x86$') { continue }
    $id = "$($p[0]):$($p[1]):$($p[3])"
    if ($seen[$id]) { continue }
    $file = "$lib\$($p[0].Replace('.','\'))\$($p[1])\$($p[2])\$($p[1])-$($p[2])$(if ($p.Count -gt 3) { "-$($p[3])" }).jar"
    if (Test-Path $file) { $seen[$id] = 1; $file }
}
$client = "$lib\com\mojang\minecraft\1.20.1\minecraft-1.20.1-client.jar"
$cp = (@($cp) + $client) -join ';'

$runs = foreach ($name in 'alone', 'modpack') {
    $dir = "$Work\$name"
    if (Test-Path "$dir\saves\odmtest") { Remove-Item -Recurse -Force "$dir\saves\odmtest" }
    if (Test-Path "$dir\mods") { Remove-Item -Recurse -Force "$dir\mods" }
    if (Test-Path "$dir\config\odmgear-common.toml") { Remove-Item "$dir\config\odmgear-common.toml" }   # always test the defaults
    New-Item -ItemType Directory -Force "$dir\mods" | Out-Null
    Copy-Item $jar, $test "$dir\mods"
    if ($name -eq 'modpack') { Copy-Item "$ModsFrom\*.jar" "$dir\mods" -Exclude 'odmgear*' }
    'pauseOnLostFocus:false', 'fullscreen:false', 'lang:ja_jp', 'soundCategory_master:0.0', 'renderDistance:8', 'maxFps:60',
        'onboardAccessibility:false', 'skipMultiplayerWarning:true', 'tutorialStep:none', 'guiScale:2' |
        Set-Content "$dir\options.txt" -Encoding ascii
    $a = @('-Xmx3G', "-Dforgewrapper.librariesDir=$lib", "-Dforgewrapper.minecraft=$client",
        "-Dforgewrapper.installer=$lib\net\minecraftforge\forge\1.20.1-47.4.28\forge-1.20.1-47.4.28-installer.jar",
        '-cp', $cp, 'io.github.zekerzhayard.forgewrapper.installer.Main',
        '--username', 'Tester', '--version', '1.20.1', '--gameDir', $dir, '--assetsDir', "$prism\assets", '--assetIndex', '5',
        '--uuid', '00000000000000000000000000000001', '--accessToken', '0', '--userType', 'legacy', '--versionType', 'release',
        '--launchTarget', 'forgeclient', '--fml.forgeVersion', '47.4.28', '--fml.mcVersion', '1.20.1',
        '--fml.forgeGroup', 'net.minecraftforge', '--fml.mcpVersion', '20230612.114412', '--width', '1100', '--height', '640')
    $proc = Start-Process "$prism\java\java-runtime-gamma\bin\java.exe" -ArgumentList $a -WorkingDirectory $dir -PassThru -NoNewWindow `
        -RedirectStandardOutput "$dir\out.txt" -RedirectStandardError "$dir\err.txt"
    [pscustomobject]@{ Name = $name; Dir = $dir; Proc = $proc }
}
$deadline = (Get-Date).AddSeconds($TimeoutSec)
foreach ($r in $runs) {
    $left = [int]($deadline - (Get-Date)).TotalMilliseconds
    if (-not $r.Proc.WaitForExit([Math]::Max(1, $left))) { "$($r.Name): TIMEOUT"; $r.Proc.Kill() }
    "== $($r.Name)"
    Select-String -Path "$($r.Dir)\out.txt" -Pattern 'ODMTEST (.*)$' | ForEach-Object { $_.Matches[0].Groups[1].Value }
}
