# Builds build\libs\odmgear-<version>.jar offline, using only what Prism Launcher already downloaded.
# Extra sources can be built into a second jar with -Source / -Name (used for the self-test mod).
param(
    [string]$Source = "$PSScriptRoot\src\main",
    [string]$Name = 'odmgear-1.1.0',
    [string[]]$ExtraClasspath = @(),
    [string]$Prism = "$env:APPDATA\PrismLauncher"
)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$lib = "$Prism\libraries"
$bin = "$Prism\java\java-runtime-gamma\bin"      # JDK 17
$dev = "$root\build\dev"
$forge = "$lib\net\minecraftforge\forge\1.20.1-47.4.28\forge-1.20.1-47.4.28"
$mcp = '1.20.1-20230612.114412'
$srg = "$lib\net\minecraft\client\$mcp\client-$mcp-srg.jar"
$fart = "$lib\net\minecraftforge\ForgeAutoRenamingTool\0.1.22\ForgeAutoRenamingTool-0.1.22-all.jar"

function Assert-Ok($what) { if ($LASTEXITCODE -ne 0) { throw "$what failed ($LASTEXITCODE)" } }

# One-time: Minecraft and Forge with readable (official) names.
if (-not (Test-Path "$dev\forge-universal.jar")) {
    New-Item -ItemType Directory -Force $dev | Out-Null
    & "$bin\java.exe" -cp $fart "$root\tools\MakeMap.java" "$lib\net\minecraft\client\$mcp\client-$mcp-mappings.txt" `
        "$lib\de\oceanlabs\mcp\mcp_config\$mcp\mcp_config-$mcp-mappings-merged.txt" "$dev\off2srg.tsrg" "$dev\srg2off.tsrg"
    Assert-Ok 'MakeMap'
    foreach ($j in @(@($srg, 'mc'), @("$forge-client.jar", 'forge-client'), @("$forge-universal.jar", 'forge-universal'))) {
        & "$bin\java.exe" -jar $fart --input $j[0] --output "$dev\$($j[1]).jar" --map "$dev\srg2off.tsrg" `
            --lib $srg --lib "$forge-universal.jar" | Out-Null
        Assert-Ok "remap $($j[1])"
    }
}

# Library jars named by the launcher's metadata.
$names = foreach ($f in 'net.minecraftforge\47.4.28', 'net.minecraft\1.20.1', 'org.lwjgl3\3.3.1') {
    $meta = Get-Content "$Prism\meta\$f.json" -Raw | ConvertFrom-Json
    $meta.libraries.name
}
$names += 'net.minecraftforge:fmlcore:1.20.1-47.4.28', 'net.minecraftforge:javafmllanguage:1.20.1-47.4.28'
$libs = foreach ($n in $names) {
    $p = $n.Split(':')
    $file = "$lib\$($p[0].Replace('.','\'))\$($p[1])\$($p[2])\$($p[1])-$($p[2])$(if ($p.Count -gt 3) { "-$($p[3])" }).jar"
    if (Test-Path $file) { $file }
}
$cp = (@("$dev\forge-client.jar", "$dev\forge-universal.jar", "$dev\mc.jar") + $ExtraClasspath + $libs) -join ';'

$out = "$root\build\$Name"
if (Test-Path $out) { Remove-Item -Recurse -Force $out }
New-Item -ItemType Directory -Force "$out\classes", "$root\build\libs" | Out-Null
$files = Get-ChildItem "$Source\java" -Recurse -Filter *.java | ForEach-Object { '"' + $_.FullName.Replace('\', '/') + '"' }
$opts = @('-encoding UTF-8', '-proc:none', '-nowarn', '--release 17', "-d `"$("$out\classes".Replace('\','/'))`"", "-cp `"$($cp.Replace('\','/'))`"") + $files
[IO.File]::WriteAllLines("$out\javac.args", $opts)
& "$bin\javac.exe" "@$out\javac.args"
Assert-Ok 'javac'
Copy-Item "$Source\resources\*" "$out\classes" -Recurse
& "$bin\jar.exe" --create --file "$out\dev.jar" -C "$out\classes" .
Assert-Ok 'jar'

# Back to the SRG names the game uses at runtime.
$fartArgs = @('-jar', $fart, '--input', "$out\dev.jar", '--output', "$root\build\libs\$Name.jar", '--map', "$dev\off2srg.tsrg",
    '--lib', "$dev\forge-client.jar", '--lib', "$dev\forge-universal.jar", '--lib', "$dev\mc.jar")
foreach ($x in $ExtraClasspath) { $fartArgs += '--lib', $x }
& "$bin\java.exe" @fartArgs | Out-Null
Assert-Ok 'reobfuscate'
Get-Item "$root\build\libs\$Name.jar" | ForEach-Object { "$($_.FullName) ($($_.Length) bytes)" }
