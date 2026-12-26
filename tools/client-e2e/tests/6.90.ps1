# 6.90 Prayer of Mending has five charges, heals the priest at the first blow and jumps to the companion with four.
$enemy = 'Servant of Allistarj'
@{
    Account = 'tester8'; Character = 'Mending'; NeedsCommit = '0a294c79'
    Seconds = 190
    Patience = 5 # the fight goes on: no logout, the client is closed
    Helpers = @{ F2 = '/say .companion Traveller'; F3 = '/cast [target=player] Prayer of Mending'; F4 = '/target Traveller'
        F8 = "/target $enemy`n/cast Shadow Word: Pain" }
    Watch = @{ log = $true; auras = $true; cast = $true; own = $true; combat = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 35; setup = 'companion was not summoned' } }
        @{ Keys = @('F3'); Every = 2500; Observe = @{ name = 'pray'; cond = 'buff'; who = 'player'; spell = 'Prayer of Mending'; seconds = 15; setup = 'no Prayer of Mending on the priest' } }
        @{ Keys = @(); Observe = @{ name = 'five'; cond = 'stacks'; spell = 'Prayer of Mending'; count = 5; seconds = 3 } }
        @{ Keys = @('F8'); Every = 1700; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SPELL_AURA_APPLIED'; spell = 'spell=Shadow Word: Pain'; by = 'by=Mending'; seconds = 25; setup = 'Shadow Word: Pain did not reach the Servant' } }
        @{ Keys = @('F4'); Every = 1000; Observe = @{ name = 'blow'; cond = 'log'; kind = 'SWING_DAMAGE'; to = 'to=Mending'; seconds = 25; setup = 'nobody struck the priest' } }
        @{ Keys = @('F4'); Every = 1000; Observe = @{ name = 'jump'; cond = 'stacks'; who = 'target'; spell = 'Prayer of Mending'; count = 4; seconds = 6 } }
    )
    NotProven = 'The jumps after the first', 'That the range is 20 yards'
    Judge = {
        $five = Step 'five'
        Check 'It starts with five charges' $(if ($five) { $five.Met }) $(if ($five.Met) { '5' } else { 'not five' })
        $heals = @(Lines 'log' 'SPELL_HEAL', 'spell=Prayer of Mending', 'to=Mending')
        $heal = First $heals; $blow = Step 'blow'; $jump = Step 'jump'
        $worth = if ($heal) { [math]::Round($heal.F.amount / $(if ($heal.F.crit -eq 1) { 1.5 } else { 1 })) }
        Check 'The first blow heals 800' $(if ($heal) { $worth -ge 795 -and $worth -le 805 } elseif ($blow.Met) { $false }) "$worth"
        Check 'Once' $(if ($heal) { $heals.Count -eq 1 }) "$($heals.Count)"
        Check 'It jumps to the companion with four charges' $(if ($jump) { $jump.Met }) $(if ($jump.Met) { '4' } else { 'not seen' })
    }
}
