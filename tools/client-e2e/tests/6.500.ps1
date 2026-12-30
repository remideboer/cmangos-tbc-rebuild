# 6.500 The imp of the demon trainer in Northshire Abbey has the side and the level of its master, and leaves a new character alone (D-97).
$imp = 'Imp Minion'
@{
    Account = 'tester35'; Character = 'Newling'; NeedsCommit = 'b428dbe8'
    Seconds = 100
    Casts = $false
    Helpers = @{ F2 = "/target $imp" }
    Watch = @{ regard = $true; combat = $true; own = $true; log = $true; deaths = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('F2'); Every = 1500; Observe = @{ name = 'imp'; cond = 'unit'; who = 'target'; unit = $imp; seconds = 45; setup = "no $imp near the trainer" } }
        # Within eight yards of it, for as long as it would take it to attack several times.
        @{ Keys = @(); Observe = @{ name = 'beside'; cond = 'wait'; wait = 35; seconds = 38 } }
    )
    NotProven = 'That there is only one imp: see the picture', 'A trainer of the Horde, and the pets of other NPCs'
    Judge = {
        $beside = Step 'beside'
        if (!$beside) { return }
        $seen = Held 'regard' $beside.From
        Check 'The client sees a friend' ($seen.F.side -ge 5 -and $seen.F.prey -eq 0) "side $($seen.F.side), attackable $($seen.F.prey)"
        Check 'The imp has the level of its master, 8' ($seen.F.level -eq 8) "level $($seen.F.level)"
        $hits = @(Lines 'log' "by=$imp", 'to=Newling').Count; $fight = @(Lines 'combat' 'on=1').Count
        Check 'It leaves me alone' (!$hits -and !$fight) "$hits spells and blows, $fight fights in $([int] ($beside.To - $beside.From)) s"
    }
}
