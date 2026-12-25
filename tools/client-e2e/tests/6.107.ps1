# 6.107 Sinister Strike counts a fast sword as 2.4 seconds. 6.105 Evasion adds 50% to Dodge in the character window.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester9'; Character = 'Quickblade'; NeedsCommit = '17b30f47'
    Place = & (Join-Path $PSScriptRoot '..\dummies.ps1')
    Spell = 'Sinister Strike'
    Seconds = 200
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack'; F5 = '/cast Evasion' }
    Watch = @{ log = $true; cast = $true; dodge = $true; auras = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 2; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('F7', '2'); Every = 700; Observe = @{ name = 'strikes'; cond = 'hits'; count = 8; seconds = 75; setup = 'too few Sinister Strikes' } }
        @{ Keys = @('F5'); Every = 1700; Observe = @{ name = 'evasion'; cond = 'buff'; who = 'player'; spell = 'Evasion'; seconds = 15; setup = 'no Evasion' } }
        @{ Keys = @(); Observe = @{ name = 'gone'; cond = 'faded'; who = 'player'; spell = 'Evasion'; seconds = 25 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1.5; seconds = 4 } }
    )
    NotProven = 'Other instant attacks and slow weapons'
    Judge = {
        $hits = @(Lines 'hit')
        $plain = @($hits | Where-Object { $_.F.crit -eq 0 } | ForEach-Object { $_.F.damage }); $crits = @($hits | Where-Object { $_.F.crit -eq 1 } | ForEach-Object { $_.F.damage })
        $wrong = @(@($plain | Where-Object { $_ -lt 231 -or $_ -gt 309 }) + @($crits | Where-Object { $_ -lt 462 -or $_ -gt 618 }))
        Check 'It does 238 to 300, a critical hit twice that' $(if ($hits.Count) { !$wrong.Count }) "$($plain -join ', '); critical $($crits -join ', ')"
        $on = Carried 'buffs' 'Evasion'; if (!$on) { return }
        $dodge = @(Lines 'dodge'); $had = Last @($dodge | Where-Object At -lt ($on.From - 0.3)); $with = Last @($dodge | Where-Object At -le ($on.From + 1.5))
        Check 'Evasion adds 50% to Dodge' $(if ($had) { [math]::Abs($with.F.tenths - $had.F.tenths - 500) -le 5 }) "$($had.F.tenths / 10)% -> $($with.F.tenths / 10)%"
        $end = Last $dodge
        Check 'And takes it off again' $(if ($had -and $on.To) { [math]::Abs($end.F.tenths - $had.F.tenths) -le 5 }) "$($end.F.tenths / 10)%"
    }
}
