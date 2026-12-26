# 6.321 Ashtongue Talisman of Zeal: half of the Judgements leave Enduring Judgement on the enemy, 120 damage every 2 seconds.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester10'; Character = 'Commander'; NeedsCommit = 'c16d9f50'
    Seconds = 420
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F6 = '/equip Ashtongue Talisman of Zeal' }
    Watch = @{ log = $true; periodic = $true; marks = $true; cast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F6'); Every = 5000; Observe = @{ name = 'rest'; cond = 'rested'; mana = 1800; seconds = 240; setup = 'too little mana' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('1', '7', '7'); Every = 1700; Observe = @{ name = 'answer'; cond = 'debuff'; who = 'target'; spell = 'Enduring Judgement'; seconds = 110 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 5; seconds = 7 } }
    )
    NotProven = 'How often it comes'
    Judge = {
        $judged = @(Lines 'cast' 'succeeded;spell=Judgement' | Where-Object { $_.Text -match 'spell=Judgement$' }).Count
        $mark = First @(Spans 'marks' 'Enduring Judgement')
        # Eight without one happen in 4 of a thousand tests.
        Check 'A Judgement leaves Enduring Judgement' $(if ($mark) { $true } elseif ($judged -ge 8) { $false }) "after $judged Judgements"
        if ($mark -and (Step 'end')) {
            $ticks = @(Lines 'log' 'SPELL_PERIODIC_DAMAGE;spell=Enduring Judgement' | ForEach-Object { $_.F.amount + $_.F.resisted })
            Check 'It does 120 every 2 seconds' ($ticks.Count -ge 2 -and !@($ticks | Where-Object { $_ -lt 108 -or $_ -gt 160 }).Count) ($ticks -join ', ')
        }
    }
}
