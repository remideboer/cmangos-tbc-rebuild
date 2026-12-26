# 6.343 On Netherwing Ledge the quest gives a disguise, and nobody of the Dragonmaw attacks.
@{
    Account = 'tester16'; Character = 'Infiltrator'; NeedsCommit = '6dba1d82'
    Seconds = 60
    Patience = 30
    Casts = $false
    Helpers = @{ F9 = "/target Overlord Mor'ghor" }
    Watch = @{ log = $true; auras = $true; combat = $true; who = $true; own = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F9'); Every = 900; Observe = @{ name = 'overlord'; cond = 'unit'; who = 'target'; unit = "Overlord Mor'ghor"; seconds = 15; setup = "no Overlord Mor'ghor" } }
        @{ Keys = @(); Observe = @{ name = 'stand'; cond = 'wait'; wait = 10; seconds = 12 } }
    )
    NotProven = 'The look of a fel orc; see the picture of "stand"', 'Talking to the Overlord', 'That it goes at the edge of the Ledge'
    Judge = {
        $stand = Step 'stand'
        if (!$stand) { return }
        $buffs = "$((Held 'buffs' $stand.To).F.names)"
        Check 'The paladin wears the Dragonmaw Illusion' (($buffs -split '/') -contains 'Dragonmaw Illusion') $buffs
        $blow = First @(Lines 'log' 'to=Infiltrator' | Where-Object { $_.Text -match '^(SWING|SPELL|RANGE)_(DAMAGE|MISSED)' -and $_.F.by -ne 'Infiltrator' })
        Check 'Nobody attacks' (!$blow -and !@(Lines 'combat' 'on=1').Count) $(if ($blow) { $blow.Text } else { 'no blow' })
    }
}
