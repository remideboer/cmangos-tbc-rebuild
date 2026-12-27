# 6.225 Cleanse takes the slow of Frostbolt away before its 2 seconds are over, and leaves Blessing of Might.
@{
    Account = 'tester5'; Character = 'Chilled'; NeedsCommit = '3ae64f82'
    Seconds = 220
    Casts = $false
    Patience = 5 # the wizard may be far away: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack'; F6 = '/cast [target=player] Holy Light'; F5 = '/cast [target=player] Blessing of Might'; F8 = '/cast [target=player] Cleanse' }
    Watch = @{ log = $true; cast = $true; auras = $true; plates = $true; enemyCast = $true; own = $true; enemy = 'Defias Rogue Wizard' }
    Steps = @(
        @{ Keys = @('F5'); Every = 2500; Observe = @{ name = 'bless'; cond = 'buff'; who = 'player'; spell = 'Blessing of Might'; seconds = 30; setup = 'no Blessing of Might' } }
        # As in 6.28: beyond 41 yards nothing is selected, and A turns to the left until the wizard is in front.
        @{ Keys = @('F9', 'A:150'); Every = 600; Observe = @{ name = 'select'; cond = 'target'; unit = 'Defias Rogue Wizard'; full = 0; seconds = 50; clear = 'F9'; setup = 'no wizard' } }
        @{ Keys = @('W:600'); Every = 900; Observe = @{ name = 'closer'; cond = 'view'; seconds = 40; setup = 'the wizard did not come into view' } }
        @{ Keys = @('A:100'); Every = 900; After = 1800; Observe = @{ name = 'turn'; cond = 'ahead'; seconds = 40; setup = 'could not turn to the wizard' } }
        @{ Keys = @('W:500'); Every = 700; Observe = @{ name = 'frost'; cond = 'debuff'; who = 'player'; spell = 'Frostbolt'; seconds = 40; setup = 'no Frostbolt hit the paladin' } }
        @{ Keys = @('F8'); Every = 300; Observe = @{ name = 'cleanse'; cond = 'clean'; who = 'player'; spell = 'Frostbolt'; seconds = 6 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 0.5; seconds = 2 } }
        # Not judged: heal, and end the fight when the wizard comes over without mana.
        @{ Keys = @('F6', 'F7', 'F7'); Every = 1500; Observe = @{ name = 'finish'; cond = 'over'; spare = $true; seconds = 45 } }
    )
    NotProven = 'The full speed after Cleanse: the slow has less than two seconds to go, see 6.28'
    Problem = { OtherAttacker 'Defias Rogue Wizard' }
    Judge = {
        $cold = Carried 'debuffs' 'Frostbolt'
        if (!$cold) { return }
        $end = if ($cold.To) { $cold.To } else { $cold.From + 6 }
        $cleanse = First @(Lines 'cast' 'succeeded;spell=Cleanse' | Where-Object { $_.At -ge $cold.From })
        # Without a cast in the first second and a half the end of the debuff says nothing.
        $quick = $cleanse -and $cleanse.At -le $cold.From + 1.4
        Check 'Cleanse takes Frostbolt away' $(if ($quick) { $end - $cleanse.At -le 0.4 }) $(if ($cleanse) { '{0:0.0} s after the hit, gone after {1:0.0} s' -f ($cleanse.At - $cold.From), ($end - $cold.From) } else { 'no Cleanse' })
        $names = "$((Held 'buffs' ($end + 0.4)).F.names)"
        Check 'and leaves Blessing of Might' $(if ($quick) { $names -match 'Blessing of Might' }) $names
    }
}
