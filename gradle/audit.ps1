param(
    [string] $Core,
    [string] $Addon = "$PSScriptRoot/../build/libs/pyrion-combat-0.1.0-alpha.7.jar"
)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
function Read-CombatEntry($Entry) {
    if ($null -eq $Entry) { throw 'Missing archive entry' }
    $reader = [IO.StreamReader]::new($Entry.Open(), [Text.Encoding]::GetEncoding(28591))
    try { return $reader.ReadToEnd() } finally { $reader.Dispose() }
}

function Test-CombatArchive([string] $File, [bool] $IsAddon) {
    $zip = [System.IO.Compression.ZipFile]::OpenRead((Resolve-Path -LiteralPath $File).Path)
    try {
        $names = $zip.Entries.FullName
        if ($names -match 'GameTest|CombatResponse|/smoke/') { throw "Test or draft class in $File" }
        if ($IsAddon) {
            if ($names -match '^(data/|dev/kansamu/(pyrion|boss|fx)/)') { throw 'Base code, API stub or test data in addon' }
            $meta = Read-CombatEntry $zip.GetEntry('META-INF/neoforge.mods.toml')
            if ($meta -notmatch 'modId="pyrion"\s+type="optional"' -or $meta -match 'modId="curios"') {
                throw 'Unexpected base dependency'
            }
            if ($meta -notmatch 'config="pyrion_combat.mixins.json"') { throw 'Missing pose mixin metadata' }
            $mix = (Read-CombatEntry $zip.GetEntry('pyrion_combat.mixins.json')) | ConvertFrom-Json
            if ($mix.required -or $mix.mixins -or $mix.server -or ($mix.client -join ',') -ne 'PlayerPoseMixin') {
                throw 'Pose hook must be client-only and optional'
            }
            foreach ($entry in $zip.Entries) {
                if ($entry.FullName -notmatch '\.class$') { continue }
                $bytes = Read-CombatEntry $entry
                if ($bytes -cmatch 'dev/kansamu/pyrion/' -and $entry.FullName -cne 'dev/kansamu/pyrioncombat/PyrionCompat$Hooks.class') {
                    throw "Unisolated base link in $($entry.FullName)"
                }
                if ($bytes -cmatch 'top/theillusivec4/curios/|fixture/') { throw "Unexpected link in $($entry.FullName)" }
            }
            Write-Output 'Optional Pyrion dependency, isolated event hooks, client-only pose, no Curios or test data OK'
            if (($names -match 'assets/pyrion_combat/lang/.*json').Count -ne 5) { throw 'Translation count' }
            foreach ($class in 'CombatAttack','AttackTargets','AttackMove','CombatAttackClient','AttackAnimation','PyrionCompat','PyrionCompat$Hooks','CombatPoses','mixin/PlayerPoseMixin') {
                if ($names -notcontains "dev/kansamu/pyrioncombat/$class.class") { throw "Missing $class" }
            }
            if ($names -notcontains 'dev/kansamu/pyrioncombat/CombatStep.class') { throw 'No dodge implementation' }
        } else {
            if ($names -notcontains 'dev/kansamu/pyrion/BossCombat.class') { throw 'Missing core API' }
            foreach ($item in $zip.Entries) {
                if ($item.FullName -notmatch '\.(class|toml|json)$') { continue }
                $value = Read-CombatEntry $item
                if ($value -cmatch 'pyrion_combat|dev/kansamu/pyrioncombat|CombatStep|combat_feedback|combat_step|key\.pyrion\.evade') {
                    throw "Reverse reference in $($item.FullName)"
                }
            }
        }
        Write-Output "$File OK ($($zip.Entries.Count) entries)"
    } finally { $zip.Dispose() }
}
Test-CombatArchive $Addon $true
if ($Core) { Test-CombatArchive $Core $false }
Get-FileHash -LiteralPath $Addon -Algorithm SHA256 | ForEach-Object { "SHA256 $($_.Hash)" }
