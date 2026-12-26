# 6.327 Greater Mana Potion gives 700 to 900 mana, and not the same every time. Uses up three of the five potions.
$enemy = 'Theramore Combat Dummy'
$potion = '/use Greater Mana Potion'
@{
    Account = 'tester15'; Character = 'Igniter'; NeedsCommit = '5086d4cc'
    Seconds = 420
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F5 = $potion; F6 = $potion; F7 = $potion }
    Watch = @{ rage = $true; cast = $true; bag = @(6149); enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 3; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('3'); Every = 1700; Observe = @{ name = 'spend 1'; cond = 'spent'; mana = 1000; seconds = 60; setup = 'the mana does not go down' } }
        @{ Keys = @(); Observe = @{ name = 'calm 1'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('F5'); Every = 60000; Observe = @{ name = 'drink 1'; cond = 'wait'; wait = 2; seconds = 4 } }
        # A potion can be drunk every 2 minutes.
        @{ Keys = @('3'); Every = 7000; Observe = @{ name = 'cooldown 1'; cond = 'wait'; wait = 121; seconds = 124 } }
        @{ Keys = @('3'); Every = 1700; Observe = @{ name = 'spend 2'; cond = 'spent'; mana = 1000; seconds = 60; setup = 'the mana does not go down' } }
        @{ Keys = @(); Observe = @{ name = 'calm 2'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('F6'); Every = 60000; Observe = @{ name = 'drink 2'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('3'); Every = 7000; Observe = @{ name = 'cooldown 2'; cond = 'wait'; wait = 121; seconds = 124 } }
        @{ Keys = @('3'); Every = 1700; Observe = @{ name = 'spend 3'; cond = 'spent'; mana = 1000; seconds = 60; setup = 'the mana does not go down' } }
        @{ Keys = @(); Observe = @{ name = 'calm 3'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('F7'); Every = 60000; Observe = @{ name = 'drink 3'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'Health potions'
    Judge = {
        $gave = @(1..3 | ForEach-Object {
            $drink = Step "drink $_"
            if ($drink) {
                $had = Held 'bag' $drink.From; $has = Held 'bag' $drink.To
                # The biggest jump of the mana bar; what comes back by itself is far less.
                $jump = 0; $last = Held 'rage' $drink.From
                foreach ($line in @(Lines 'rage' | Where-Object { $_.At -gt $drink.From -and $_.At -le $drink.To })) { $jump = [math]::Max($jump, $line.F.now - $last.F.now); $last = $line }
                if ($had -and $has -and $has.F.i6149 -eq $had.F.i6149 - 1) { $jump }
            }
        })
        $told = $gave -join ', '
        # Up to 25 comes back by itself in the same moment.
        Check 'Every potion gives 700 to 900 mana' $(if ($gave.Count) { !@($gave | Where-Object { $_ -lt 700 -or $_ -gt 925 }).Count }) $told
        Check 'They differ' $(if ($gave.Count -eq 3) { @($gave | Select-Object -Unique).Count -ge 2 }) $told
    }
}
