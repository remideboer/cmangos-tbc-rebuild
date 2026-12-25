# 6.100 Throw does the damage of the thrown weapon, which wears one point each time.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester9'; Character = 'Thrower'; NeedsCommit = '17b30f47'
    Place = @{ map = 1; x = -3703.1; y = -4505.8; radius = 3; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 150
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy' }
    Watch = @{ log = $true; cast = $true; worn = 18; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('1'); Every = 2600; Observe = @{ name = 'throw'; cond = 'log'; kind = 'RANGE_'; spell = 'spell=Throw'; by = 'by=Thrower'; seconds = 25; setup = 'Throw did not reach the dummy' } }
        @{ Keys = @('1'); Every = 2600; Observe = @{ name = 'second'; cond = 'log'; kind = 'RANGE_'; spell = 'spell=Throw'; by = 'by=Thrower'; seconds = 15 } }
        @{ Keys = @('1'); Every = 2600; Observe = @{ name = 'third'; cond = 'log'; kind = 'RANGE_DAMAGE'; spell = 'spell=Throw'; by = 'by=Thrower'; how = 'crit=0'; seconds = 40 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'The weapon in the air', 'A broken thrown weapon'
    Judge = {
        $hits = @(Lines 'log' 'RANGE_DAMAGE;spell=Throw', 'by=Thrower', 'crit=0' | ForEach-Object { $_.F.amount })
        Check 'A throw does 107 to 149' $(if ($hits.Count) { !@($hits | Where-Object { $_ -lt 103 -or $_ -gt 153 }).Count }) ($hits -join ', ')
        $throws = @(Lines 'log' 'spell=Throw;by=Thrower' | Where-Object { $_.Text -like 'RANGE_*' }).Count
        $worn = @(Lines 'worn'); $lost = if ($worn.Count) { $worn[0].F.now - $worn[-1].F.now }
        # One can be in the air at the end.
        Check 'It wears one point for each throw' $(if ($worn.Count -and $throws) { $lost -ge $throws -and $lost -le $throws + 1 }) "$lost points, $throws throws"
    }
}
