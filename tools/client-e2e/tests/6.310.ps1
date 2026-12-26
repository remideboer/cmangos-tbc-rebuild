# 6.310 A warrior who strikes nobody gains rage from the blows he takes.
$enemy = 'Servant of Allistarj'
@{
    Account = 'tester3'; Character = 'Shackle'; NeedsCommit = 'f47caaf9'
    Seconds = 130
    Patience = 5 # the servant fights on: no logout, the client is closed
    Casts = $false
    Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack' }
    Watch = @{ log = $true; rage = $true; own = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F9'); Every = 900; Observe = @{ name = 'select'; cond = 'unit'; who = 'target'; unit = $enemy; seconds = 20; setup = 'no Servant of Allistarj' } }
        @{ Keys = @('W:400'); Every = 700; Observe = @{ name = 'struck'; cond = 'log'; kind = 'SWING_DAMAGE'; to = 'to=Shackle'; seconds = 30; setup = 'nobody strikes the warrior' } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'stand'; cond = 'wait'; wait = 30; seconds = 33 } }
    )
    NotProven = 'The same for a bear', 'Berserker Rage'
    Problem = { if (@(Lines 'log' 'by=Shackle' | Where-Object { $_.Text -match '^SWING_' }).Count) { 'the warrior struck too' } }
    Judge = {
        $stand = Step 'stand'
        if ($stand) {
            $blows = @(Lines 'log' 'to=Shackle' | Where-Object { $_.Text -match '^(SWING|SPELL)_DAMAGE' -and $_.At -le $stand.To })
            $hurt = [int] ($blows | ForEach-Object { $_.F.amount } | Measure-Object -Sum).Sum
            $start = (First (Lines 'rage')).F.now; $end = (Held 'rage' $stand.To).F.now
            # Unit::RewardRage: 2.5 rage for every 274.7 damage at level 70, and the rest is not shown.
            $want = $hurt / 274.7 * 2.5
            Check 'The blows give rage' $(if ($want -ge 3) { $end -gt $start }) "$start to $end with $($blows.Count) blows for $hurt"
            Check 'as much as the damage is worth' $(if ($want -ge 3 -and $end -lt 100) { [math]::Abs($end - $start - $want) -le 2 + 0.15 * $want }) ('{0} of about {1:0.0}' -f ($end - $start), $want)
        }
    }
}
