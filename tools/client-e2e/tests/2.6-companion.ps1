# 2.6 with a companion: Holy Shock heals it, and Righteous Defense takes its attacker over.
# Not where the character starts: there two enemies hit, and it dies while the server keeps it after the client was closed.
# A practice dummy does no harm and nothing else joins.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester'; Character = 'Holyshock'; NeedsCommit = '807f08b5' # the heal log shows the full heal
    Place = @{ map = 1; x = -3689.5; y = -4506.0; radius = 6; fix = 'Run place-execute.ps1 -Who Holyshock.' }
    Seconds = 200
    Patience = 5 # the enemy goes on fighting: no logout, the client is closed
    Helpers = @{
        F6 = '/say .companion Execute'; F7 = '/target Execute'; F11 = '/say .companion dismiss'
        # One key, so that the companion is selected again at once.
        F9 = "/target $enemy`n/petattack`n/target Execute"
    }
    Watch = @{ forms = $true; aggro = $true; log = $true; cast = $true; chat = $true }
    Steps = @(
        @{ Keys = @('F6'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F7'); Every = 1000; Observe = @{ name = 'companion'; cond = 'unit'; who = 'target'; unit = 'Execute'; seconds = 12; setup = 'companion could not be selected' } }
        @{ Keys = @('3'); Every = 2000; Observe = @{ name = 'taunt-idle'; cond = 'error'; text = 'Target is in combat'; seconds = 10 } }
        @{ Keys = @('F9'); Every = 2500; Observe = @{ name = 'engage'; cond = 'unit'; who = 'targettargettarget'; unit = 'Execute'; seconds = 25; setup = 'no enemy attacked the companion' } }
        @{ Keys = @('3'); Every = 600; Observe = @{ name = 'taunt'; cond = 'unit'; who = 'targettargettarget'; unit = 'Holyshock'; seconds = 9 } }
        @{ Keys = @('2'); Every = 2000; Observe = @{ name = 'heal'; cond = 'log'; kind = 'SPELL_HEAL'; spell = 'Holy Shock'; by = 'to=Execute'; seconds = 20 } }
        @{ Keys = @('F11'); Every = 4000; Observe = @{ name = 'dismiss'; cond = 'chat'; text = 'dismissed'; seconds = 10 } }
        # Holy Shock is ready again after 15 seconds.
        @{ Keys = @('F1'); Every = 1000; Observe = @{ name = 'myself'; cond = 'unit'; who = 'target'; unit = 'Holyshock'; seconds = 10 } }
        @{ Keys = @('2'); Every = 2000; Observe = @{ name = 'own heal'; cond = 'log'; kind = 'SPELL_HEAL'; spell = 'Holy Shock'; by = 'to=Holyshock'; seconds = 25 } }
    )
    NotProven = 'That the enemy walks to the paladin: only its target is seen; compare the pictures',
        'Righteous Defense with more than one attacker (it takes three at most)', 'That the health bar of the companion rises: the dummy does not hurt it. 2.6-alone shows that for the paladin'
    Problem = {
        $taunted = First (Lines 'step' 'taunt' | Where-Object Text -eq 'taunt')
        $cast = First (Lines 'cast' 'succeeded;spell=Righteous Defense')
        $gone = First @(Lines 'aggro' 'on=nil' | Where-Object { $taunted -and $_.At -ge $taunted.At })
        if ($timeouts -contains 'taunt' -and $gone -and (!$cast -or $gone.At -lt $cast.At)) { 'the enemy was gone from the fight before Righteous Defense' }
    }
    Judge = {
        CheckForms
        $until = First (@(Lines 'met' 'taunt-idle') + @(Lines 'timeout' 'taunt-idle') + $finished)
        $refusals = @(Lines 'error' | Where-Object At -le $until.At)
        # DummySpells.java:124: nobody attacks the friend. The client text is "Target is in combat".
        Check 'Righteous Defense without an attacker: Target is in combat' $(if ($refusals.Count) { [bool] @($refusals | Where-Object { $_.Text -eq 'Target is in combat' }).Count }) (($refusals | ForEach-Object Text | Select-Object -Unique) -join ', ')
        $before = First (Lines 'aggro' 'on=Execute')
        $turned = First @(Lines 'aggro' 'on=Holyshock' | Where-Object { $before -and $_.At -gt $before.At })
        $cast = Last @(Lines 'cast' 'succeeded;spell=Righteous Defense' | Where-Object { !$turned -or $_.At -le $turned.At + 0.3 })
        $inTime = $turned -and $cast -and $turned.At - $cast.At -le 2
        Check 'The enemy turns to the paladin' $(if ($inTime) { $true } elseif ($timeouts -contains 'taunt') { $false }) (((Lines 'aggro') | ForEach-Object { $_.F.on }) -join ' -> ')
        $heal = First (Lines 'log' 'SPELL_HEAL', 'spell=Holy Shock', 'to=Execute')
        # Rank 5 (33074) heals for 913 or more, and CMaNGOS Unit::DealHeal logs all of it, also at full health.
        Check 'Holy Shock heals the companion' $(if ($heal) { $heal.F.amount -ge 913 } elseif ($timeouts -contains 'heal') { $false }) $(if ($heal) { "$($heal.F.amount)$(if ($heal.F.crit) { ' critical' })" })
        $own = First (Lines 'log' 'SPELL_HEAL', 'spell=Holy Shock', 'to=Holyshock')
        Check 'Holy Shock on yourself shows the full heal' $(if ($own) { $own.F.amount -ge 913 } elseif ($timeouts -contains 'own heal') { $false }) $(if ($own) { "$($own.F.amount)$(if ($own.F.crit) { ' critical' })" })
    }
}
