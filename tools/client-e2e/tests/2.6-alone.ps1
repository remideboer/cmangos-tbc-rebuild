# 2.6 without a companion: Holy Shock hurts an enemy and heals yourself; Righteous Defense on an enemy is refused.
# At the Servant, where the character starts: a practice dummy does not hit back, and only a hurt paladin can show a heal.
# Two enemies hit there and go on for a minute after the client was closed. Lay on Hands was not enough to survive that, so
# run place-execute.ps1 -Who Holyshock and 2.6-companion first, and place this test last.
$enemy = 'Servant of Allistarj'
@{
    Account = 'tester'; Character = 'Holyshock'; NeedsCommit = 'b3573361' # the Servant stays at 1 health
    Seconds = 200
    Patience = 5 # the enemy goes on fighting: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F8 = '/click TargetFrame LeftButton'; F6 = '/cast [target=player] Lay on Hands'; F7 = "/target $enemy" }
    Watch = @{ forms = $true; own = $true; enemy = $enemy; log = $true; cast = $true }
    Steps = @(
        # Holy Shock (button 2) reaches 20 yards; the paladin stands at 15.
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 2; seconds = 30; clear = 'F9'; setup = 'no enemy in range' } }
        @{ Keys = @('2'); Every = 2500; Observe = @{ name = 'damage'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'Holy Shock'; by = 'by=Holyshock'; seconds = 40 } }
        @{ Keys = @(); Observe = @{ name = 'hurt'; cond = 'hurt'; who = 'player'; button = 2; seconds = 60; setup = 'the enemy did not hurt the paladin' } }
        @{ Keys = @('F1'); Every = 1000; Observe = @{ name = 'myself'; cond = 'unit'; who = 'target'; unit = 'Holyshock'; seconds = 10; setup = 'F1 did not select the paladin' } }
        @{ Keys = @('2'); Every = 2500; Observe = @{ name = 'heal'; cond = 'log'; kind = 'SPELL_HEAL'; spell = 'Holy Shock'; by = 'to=Holyshock'; seconds = 25 } }
        # Not judged: it keeps the character alive.
        @{ Keys = @('F6'); Every = 1500; Observe = @{ name = 'recover'; cond = 'healthy'; who = 'player'; full = 90; seconds = 10 } }
        # Last: when no answer comes, the run ends here.
        @{ Keys = @('F7'); Every = 700; Observe = @{ name = 'enemy again'; cond = 'target'; unit = $enemy; full = 0; seconds = 8; setup = 'enemy could not be selected again' } }
        # The client does not refuse a friendly spell on an enemy: it asks for a target. F8 is the click of the player on the
        # portrait of the enemy (SecureUnitButton_OnClick in SecureTemplates.lua), and only then there is an answer.
        @{ Keys = @('3', 'F8'); Every = 1200; Observe = @{ name = 'taunt-enemy'; cond = 'error'; text = 'Invalid target'; seconds = 8 } }
    )
    NotProven = 'Righteous Defense on an enemy: the button alone gives no text, only a hand to choose a target; the test clicks the enemy',
        'The light effect on the target', 'Other ranks of Holy Shock; the button is rank 5'
    Judge = {
        CheckForms
        $refusals = @($lines | Where-Object { $_.Kind -eq 'error' -and $_.At -le (First (@(Lines 'met' 'taunt-enemy') + @(Lines 'timeout' 'taunt-enemy') + $finished)).At })
        Check 'Righteous Defense on an enemy: Invalid target' $(if ($refusals.Count) { [bool] @($refusals | Where-Object { $_.Text -eq 'Invalid target' }).Count }) (($refusals | ForEach-Object Text | Select-Object -Unique) -join ', ')
        $damage = First (Lines 'log' 'SPELL_DAMAGE', 'spell=Holy Shock', 'by=Holyshock', 'to=Servant')
        $missed = @(Lines 'log' 'SPELL_MISSED', 'spell=Holy Shock').Count
        # At 1 health a hit takes nothing away, so then there is nothing to measure.
        $until = First (@($damage) + @(Lines 'timeout' 'damage') + $finished | Where-Object { $_ })
        $health = Last @(Lines 'enemy' | Where-Object At -lt $until.At)
        $spent = $health -and $health.F.health -le 1
        Check 'Holy Shock does damage to an enemy' $(if ($damage -and $damage.F.amount -gt 0) { $true } elseif ($spent) { $null } elseif ($damage) { $false } elseif ($missed) { $null } elseif ($timeouts -contains 'damage') { $false }) "$(if ($damage) { "$($damage.F.amount)$(if ($damage.F.crit) { ' critical' })" } else { "$missed misses" })$(if ($spent) { ', the enemy was at 1 health' })"
        $heal = First (Lines 'log' 'SPELL_HEAL', 'spell=Holy Shock', 'to=Holyshock')
        Check 'Holy Shock heals yourself' $(if ($heal) { $heal.F.amount -gt 0 } elseif ($timeouts -contains 'heal') { $false }) $(if ($heal) { "$($heal.F.amount)$(if ($heal.F.crit) { ' critical' })" })
        if ($heal) {
            $own = @(Lines 'own')
            $before = Last @($own | Where-Object At -lt ($heal.At - 0.3))
            $after = @($own | Where-Object { $_.At -ge $heal.At - 0.3 -and $_.At -le $heal.At + 1 } | ForEach-Object { $_.F.health } | Measure-Object -Maximum).Maximum
            Check 'The health bar rises' ([bool] ($before -and $after -gt $before.F.health)) "$($before.F.health) -> $after"
        }
    }
}
