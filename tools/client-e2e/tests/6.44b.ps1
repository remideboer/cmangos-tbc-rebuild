# 6.44b Shadow Word: Death does nothing to the priest when the target dies of it.
$enemy = 'Defias Bandit'
@{
    Account = 'tester15'; Character = 'Reaper'; NeedsCommit = '35d96bd4'
    Seconds = 70
    Patience = 30
    Helpers = @{ F9 = "/target $enemy" }
    Watch = @{ log = $true; cast = $true; own = $true; deaths = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; setup = 'no bandit in range' } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'death'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Shadow Word: Death'; by = 'by=Reaper'; seconds = 15; setup = 'Shadow Word: Death did not land' } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'The blow on the priest when the target lives (6.44)'
    Problem = {
        $hit = First (Lines 'log' 'SPELL_DAMAGE;spell=Shadow Word: Death', 'by=Reaper')
        if ($hit -and !@(Lines 'death' 'Defias Bandit' | Where-Object { [math]::Abs($_.At - $hit.At) -le 1 }).Count) { 'the bandit lived' }
        elseif ($hit -and @(Lines 'log' '_DAMAGE', 'to=Reaper' | Where-Object { $_.Text -notlike '*Shadow Word: Death*' -and $_.At -ge $hit.At - 0.5 }).Count) { 'somebody else struck the priest' }
    }
    Judge = {
        $hit = First (Lines 'log' 'SPELL_DAMAGE;spell=Shadow Word: Death', 'by=Reaper', 'to=Defias Bandit')
        $before = if ($hit) { Held 'own' ($hit.At + 0.1) }
        $lower = @(Lines 'own' | Where-Object { $before -and $_.At -gt $before.At -and $_.At -le $hit.At + 3 -and $_.F.health -lt $before.F.health })
        Check 'The priest loses nothing' $(if ($before) { !$lower.Count }) $(if ($before) { "$($before.F.health) to $((Last (Lines 'own')).F.health) health, $($hit.F.amount) damage" })
    }
}
