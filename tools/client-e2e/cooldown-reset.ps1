# A spell that makes other spells ready again: 2.7b Preparation, 2.8a Cold Snap, 2.8b Readiness.
param([Parameter(Mandatory)] [hashtable] $Who, [Parameter(Mandatory)] [string] $Spell, [Parameter(Mandatory)] [int] $Button, [Parameter(Mandatory)] [int[]] $Others)
$Who + @{
    NeedsCommit = 'f9afd9f6'
    Seconds = 100
    Patience = 30
    Helpers = @{}
    Reset = @{ Spell = $Spell; Button = $Button; Others = $Others }
    Watch = @{ cast = $true; cooldowns = @($Others) + $Button }
    Steps = @(
        # The server keeps a cooldown over a relog, so a second run within minutes cannot start.
        @{ Keys = @(); Observe = @{ name = 'free'; cond = 'idle'; buttons = @($Others) + $Button; seconds = 8; setup = 'a cooldown of an earlier run is still going' } }
        @{ Keys = @($Others | ForEach-Object { "$_" }); Every = 1800; Observe = @{ name = 'used'; cond = 'cooling'; buttons = @($Others); seconds = 30; setup = 'the other spells got no cooldown' } }
        @{ Keys = @(); Observe = @{ name = 'wait'; cond = 'wait'; wait = 1.5; seconds = 4 } }
        @{ Keys = @("$Button"); Every = 1700; Observe = @{ name = 'reset'; cond = 'cast'; spell = $Spell; seconds = 10; setup = "$Spell was not cast" } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1.5; seconds = 4 } }
    )
    NotProven = 'That the spells can be cast again: the test reads the clock on the buttons', 'Other spells than the ones pressed'
    Judge = {
        $reset = $definition.Reset
        $cast = First (Lines 'cast' "succeeded;spell=$($reset.Spell)")
        if (!$cast) { return }
        foreach ($button in $reset.Others) {
            $states = @(Lines "cooldown$button")
            $before = Last @($states | Where-Object At -lt ($cast.At - 0.05))
            $after = Last @($states | Where-Object At -le ($cast.At + 1))
            # The global cooldown is not longer than 1.5 seconds.
            $had = $before -and $before.F.tenths -gt 16
            Check "Button $button is ready again" $(if ($had) { $after.F.tenths -le 16 }) $(if ($had) { '{0} s before, {1} s after' -f ($before.F.tenths / 10), ($after.F.tenths / 10) } else { 'it had no cooldown' })
        }
        $own = Last (Lines "cooldown$($reset.Button)")
        Check "$($reset.Spell) itself has a cooldown" $(if ($own) { $own.F.tenths -gt 600 }) $(if ($own) { "$($own.F.tenths / 10) s" })
    }
}
