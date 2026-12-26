# 6.309 The gas of the Toxic Tunnels in Naxxramas hurts whoever comes too close, without a fight. The paladin only stands there,
# and dies 40 seconds after the login, so the test ends after 20. Only a new start of the world brings it back.
@{
    Account = 'tester13'; Character = 'Gassed'; NeedsCommit = '5b159c99'
    Seconds = 70
    Patience = 5
    Casts = $false
    Helpers = @{}
    Watch = @{ log = $true; periodic = $true; own = $true; combat = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'stand'; cond = 'wait'; wait = 20; seconds = 25 } }
    )
    NotProven = 'The look of the clouds'
    Problem = { $own = First @(Lines 'own' | Where-Object { $_.F.health -gt 1 }); if (!$own) { 'the paladin was dead at the login' } }
    Judge = {
        $gas = @(Lines 'log' 'to=Gassed' | Where-Object { $_.Text -match '^SPELL_(PERIODIC_)?DAMAGE' -and $_.F.by -ne 'Gassed' })
        $told = ($gas | ForEach-Object { "$($_.F.by): $($_.F.amount + $_.F.resisted)" } | Select-Object -Unique) -join ', '
        Check 'The gas hurts again and again' ($gas.Count -ge 3) "$($gas.Count) times; $told"
        Check 'for about 250 each time' $(if ($gas.Count) { !@($gas | Where-Object { $n = $_.F.amount + $_.F.resisted + $_.F.absorbed; $n -lt 150 -or $n -gt 400 }).Count }) $told
        $last = Last $gas
        Check 'It starts no fight' $(if ($last) { !@(Lines 'combat' 'on=1' | Where-Object At -le $last.At).Count }) $(if ($last) { "until $($last.At) s" })
    }
}
