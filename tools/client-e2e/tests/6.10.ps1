# 6.10 The Protectorate Nether Drake flies a round of a minute with the player and puts them down where it began.
. (Join-Path $PSScriptRoot '..\talk.ps1')
$ready = "I'm ready to fly"
@{
    Account = 'tester3'; Character = 'Netherdrake'; NeedsCommit = '7ea6af81'
    Place = @{ map = 530; x = 4271.6; y = 2127.7; radius = 12; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 170
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Protectorate Nether Drake' @{ F2 = "/run ClientE2E_Choose(`"$ready`")" }
    Watch = @{ control = $true; position = $true; life = $true; inside = $true }
    Steps = @(
        TalkTo 'Protectorate Nether Drake' 'gossip'
        LookFor 'ground' 2
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'off'; cond = 'control'; on = $false; seconds = 15 } }
        LookFor 'high' 20
        @{ Keys = @(); Observe = @{ name = 'flight'; cond = 'control'; on = $true; seconds = 90 } }
        LookFor 'end' 5
    )
    NotProven = $ClickNotTested, 'That the player sits on the drake; see the pictures', 'The bombs of On Nethery Wings, which the player throws on the way'
    Judge = {
        $ground = Step 'ground'; $off = Step 'off'; $high = Step 'high'; $flight = Step 'flight'; $end = Step 'end'
        if (!$off) { return }
        Check 'The drake takes off' $off.Met (WhyNot $ready)
        if (!$high) { return }
        # The map of Netherstorm is 5575 yards wide and two thirds of that high.
        $yards = { param($a, $b) [math]::Sqrt([math]::Pow(($a.F.x - $b.F.x) * 5575 / 1e6, 2) + [math]::Pow(($a.F.y - $b.F.y) * 3717 / 1e6, 2)) }
        $from = Held 'position' $ground.To; $away = & $yards $from (Held 'position' $high.To)
        Check 'It flies away' ($away -gt 100) "$([math]::Round($away)) yards after twenty seconds"
        if (!$flight) { return }
        Check 'The player gets off within a minute and a half' $flight.Met "$([math]::Round($flight.To - $off.To)) seconds"
        if (!$end) { return }
        $back = & $yards $from (Held 'position' $end.To); $life = Held 'life' $end.To
        Check 'back where it began' ($back -le 20) "$([math]::Round($back)) yards from the start"
        Check 'alive and on the ground' ($life.F.state -eq 'alive' -and (Held 'falling' $end.To).F.on -ne 1) "$($life.Text)"
    }
}
