# 6.277 A priest as companion does not put Vampiric Embrace on itself or on the player, standing still or in a fight.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester28'; Character = 'Captain'; NeedsCommit = '3cd9f971'
    Seconds = 150
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Umbral'; F8 = '/petattack'; F9 = '/targetenemy' }
    Watch = @{ log = $true; chat = $true; auras = $true; petBuffs = $true; pet = $true; marks = $true; ally = 'Umbral'; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @(); Observe = @{ name = 'stand'; cond = 'wait'; wait = 30; seconds = 34 } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('F8'); Every = 4000; Observe = @{ name = 'fight'; cond = 'debuff'; who = 'target'; spell = 'Shadow Word: Pain'; seconds = 40; setup = 'the priest did not fight' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 15; seconds = 18 } }
    )
    NotProven = 'That it puts Vampiric Embrace on the enemy when it is told to (6.279)'
    Judge = {
        $stand = Step 'stand'; $end = Step 'end'
        if (!$end -or !$end.Met) { return }
        if ("$((Held 'pet' $stand.To).F.name)" -ne 'Umbral') { Check 'Umbral stands beside me' $null "$((Held 'pet' $stand.To).Text)"; return }
        foreach ($who in @(@('buffs', 'me'), @('petbuffs', 'Umbral'))) {
            $spans = @(Spans $who[0] 'Vampiric Embrace')
            Check "No Vampiric Embrace on $($who[1])" (!$spans.Count) $(if ($spans.Count) { 'from {0:0} s' -f $spans[0].From } else { "$((Held $who[0] $stand.To).F.names)" })
        }
    }
}
