# 6.510 A companion with full bags says so, on the portrait and on the frame of the target, and the food stays.
# At a practice dummy, where nobody strikes. The add-on CompanionPartyBar must be the one that gives a dropped item.
# After a start of the world: 6.510, then 6.511 or 6.509. Both give food away, and 6.509 needs the whole stack.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester38'; Character = 'Almsgiver'; NeedsCommit = '32fd8bab'
    Patience = 30
    Casts = $false
    Goods = $true
    Seconds = 90
    Helpers = @{ F2 = '/say .companion summon Packmule'; F3 = '/run ClientE2E_Give(8952, "portrait1")'; F4 = '/target Packmule'; F5 = '/run ClientE2E_Give(8952, "target")' }
    Watch = @{ items = @{ used = 8952; made = 22829 }; cursor = $true; chat = $true; talk = $true; who = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'the companion was not summoned' } }
        LookFor 'here' 5
        @{ Keys = @('F3'); Every = 900; Observe = @{ name = 'portrait'; cond = 'wait'; wait = 5; seconds = 8 } }
        @{ Keys = @('F4'); Every = 900; Observe = @{ name = 'friend'; cond = 'unit'; who = 'target'; unit = 'Packmule'; seconds = 10; setup = 'the companion was not selected' } }
        @{ Keys = @('F5'); Every = 900; Observe = @{ name = 'body'; cond = 'wait'; wait = 5; seconds = 8 } }
    )
    NotProven = 'A drop on the companion itself in the world: that needs the mouse'
    Problem = {
        $gone = First @(Lines 'pressed' @('done=0') | Where-Object { $_.F.what -match '^(give|pack) |^CompanionPartyBar' })
        if ($gone) { "$($gone.F.what): $($gone.F.why); is the new add-on CompanionPartyBar there?" }
    }
    Judge = {
        foreach ($name in 'portrait', 'body') {
            $s = Step $name; if (!$s) { return }
            $said = @(Lines 'talk' @('kind=party', 'from=Packmule', 'No room in my bags for that.') | Where-Object { $_.At -ge $s.From -and $_.At -le $s.To + 0.5 })
            Check "$(@{ portrait = 'On the portrait'; body = 'On the target frame' }[$name]): Packmule says that there is no room" ($said.Count -eq 1) "$($said.Count) times"
        }
        $all = @(Lines 'items' | ForEach-Object { [int] $_.F.used } | Select-Object -Unique)
        Check 'I keep the food' ($all.Count -eq 1 -and $all[0] -gt 0) "$($all -join ' -> ')"
    }
}
