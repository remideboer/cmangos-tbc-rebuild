# 6.220 One aura and one blessing of each paladin: the next one takes the place of the last.
@{
    Account = 'tester6'; Character = 'Zealous'; NeedsCommit = '0cd5583a'
    Seconds = 90
    Patience = 30
    Helpers = @{ F2 = '/cast Devotion Aura'; F3 = '/cast Retribution Aura'; F4 = '/cast [target=player] Blessing of Might'; F5 = '/cast [target=player] Blessing of Wisdom' }
    Watch = @{ auras = $true; sheet = $true; cast = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F2'); Every = 1700; Observe = @{ name = 'devotion'; cond = 'buff'; who = 'player'; spell = 'Devotion Aura'; seconds = 12; setup = 'no Devotion Aura' } }
        @{ Keys = @(); Observe = @{ name = 'armor'; cond = 'wait'; wait = 1.7; seconds = 4 } }
        @{ Keys = @('F3'); Every = 1700; Observe = @{ name = 'retribution'; cond = 'buff'; who = 'player'; spell = 'Retribution Aura'; seconds = 12; setup = 'no Retribution Aura' } }
        @{ Keys = @(); Observe = @{ name = 'less'; cond = 'wait'; wait = 1.7; seconds = 4 } }
        @{ Keys = @('F4'); Every = 1700; Observe = @{ name = 'might'; cond = 'buff'; who = 'player'; spell = 'Blessing of Might'; seconds = 12; setup = 'no Blessing of Might' } }
        @{ Keys = @('F5'); Every = 1700; Observe = @{ name = 'wisdom'; cond = 'buff'; who = 'player'; spell = 'Blessing of Wisdom'; seconds = 12; setup = 'no Blessing of Wisdom' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1.7; seconds = 4 } }
    )
    NotProven = 'Two paladins with an aura each'
    Judge = {
        $load = Step 'load'; $armor = Step 'armor'; $less = Step 'less'; $end = Step 'end'
        if ($less) {
            $names = "$((Held 'buffs' $less.To).F.names)" -split '/'
            Check 'Retribution Aura takes the place of Devotion Aura' ($names -contains 'Retribution Aura' -and $names -notcontains 'Devotion Aura') ($names -join '/')
            $told = @($load, $armor, $less | ForEach-Object { (Held 'sheet' $_.To).F.armor })
            Check 'The armor of Devotion Aura goes with it' $(if ($told[1] -gt $told[0]) { $told[2] -eq $told[0] }) ($told -join ', ')
        }
        if ($end) {
            $names = "$((Held 'buffs' $end.To).F.names)" -split '/'
            Check 'Blessing of Wisdom takes the place of Blessing of Might' ($names -contains 'Blessing of Wisdom' -and $names -notcontains 'Blessing of Might') ($names -join '/')
        }
    }
}
