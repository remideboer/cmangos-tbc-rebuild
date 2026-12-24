# 6.65 Prayer of Healing and Holy Nova heal the priest and the companion; Holy Nova also hurts the enemies around.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester7'; Character = 'Massprayer'; NeedsCommit = 'aec49411'
    Place = & (Join-Path $PSScriptRoot '..\dummies.ps1')
    Seconds = 180
    Patience = 5 # the dummies stay in the fight: no logout, the client is closed
    Helpers = @{ F6 = '/say .companion Frostring'; F11 = '/say .companion dismiss' }
    Watch = @{ log = $true; units = $true; cast = $true; chat = $true }
    Steps = @(
        @{ Keys = @('F6'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 40; setup = 'companion was not summoned' } }
        # No target: the prayer is for the whole group.
        @{ Keys = @('1'); Every = 4500; Observe = @{ name = 'prayer'; cond = 'cast'; spell = 'Prayer of Healing'; seconds = 25; setup = 'Prayer of Healing was not cast' } }
        @{ Keys = @(); Observe = @{ name = 'healed'; cond = 'wait'; wait = 1.5; seconds = 4 } }
        @{ Keys = @('2'); Every = 1700; Observe = @{ name = 'nova'; cond = 'cast'; spell = 'Holy Nova'; seconds = 20; setup = 'Holy Nova was not cast' } }
        @{ Keys = @(); Observe = @{ name = 'counted'; cond = 'wait'; wait = 1.5; seconds = 4 } }
        @{ Keys = @('F11'); Every = 4000; Observe = @{ name = 'dismiss'; cond = 'chat'; text = 'dismissed'; seconds = 10 } }
    )
    NotProven = 'A group with real players', 'The light of Holy Nova'
    Judge = {
        foreach ($spell in 'Prayer of Healing', 'Holy Nova') {
            $cast = First (Lines 'cast' "succeeded;spell=$spell"); if (!$cast) { continue }
            $healed = @(Lines 'log' 'SPELL_HEAL', "spell=$spell;by=Massprayer" | Where-Object { $_.F.amount -gt 0 } | ForEach-Object { $_.F.to } | Select-Object -Unique)
            Check "$spell heals the priest and the companion" ($healed -contains 'Massprayer' -and $healed -contains 'Frostring') ($healed -join ', ')
        }
        $nova = First (Lines 'cast' 'succeeded;spell=Holy Nova'); if (!$nova) { return }
        $struck = @(Lines 'log' 'spell=Holy Nova;by=Massprayer' | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' })
        $n = @($struck | ForEach-Object { $_.F.unit } | Select-Object -Unique).Count
        Check 'Holy Nova hurts the six dummies' ($n -eq 6) "$n"
        $friend = @($struck | Where-Object { $_.F.to -in 'Massprayer', 'Frostring' })
        Check 'And not the group' (!$friend.Count) "$($friend.Count)"
    }
}
