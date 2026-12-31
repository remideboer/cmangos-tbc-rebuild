# 6.507 Food that makes Well Fed does so for the player too, ten seconds after the first bite (D-98).
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester37'; Character = 'Provider'; NeedsCommit = 'd84833ea'
    Seconds = 70
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/use Spicy Crawdad' }
    Watch = @{ auras = $true; stats = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        PressOnce 'F2' 'meal' 16
    )
    NotProven = 'The words of the tooltip'
    Problem = {
        $load = Step 'load'; $meal = Step 'meal'
        if ($load -and "$((Held 'buffs' $load.To).F.names)" -match 'Well Fed') { 'it was Well Fed already' }
        elseif ($meal -and !@(Lines 'buffs' | Where-Object { "$($_.F.names)" -match 'Food' })) { 'it did not eat' }
    }
    Judge = {
        $load = Step 'load'; $meal = Step 'meal'
        if (!$meal) { return }
        $with = { param($name) First @(Lines 'buffs' | Where-Object { @("$($_.F.names)" -split '/') -contains $name }) }
        $food = & $with 'Food'; $fed = & $with 'Well Fed'
        Check 'I am Well Fed' ([bool] $fed) $(if ($fed) { 'at {0:0.0} s' -f $fed.At } else { 'not in 16 s' })
        if (!$fed) { return }
        Check 'about ten seconds after the first bite' ($fed.At - $food.At -ge 8.5 -and $fed.At - $food.At -le 12) ('{0:0.0} s' -f ($fed.At - $food.At))
        $was = (Held 'stats' $load.To).F; $now = (Held 'stats' $meal.To).F
        Check 'with 30 stamina more' ($now.stamina - $was.stamina -eq 30) "$($was.stamina) -> $($now.stamina)"
        # Twenty, and a tenth more for a human.
        Check 'and 22 spirit more' ($now.spirit - $was.spirit -eq 22) "$($was.spirit) -> $($now.spirit)"
    }
}
