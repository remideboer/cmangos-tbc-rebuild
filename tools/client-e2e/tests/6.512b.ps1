# 6.512b The crew of the ship in the Deadmines sees the player fall from the gangway onto the ledge below, and does not strike through the floor (D-101).
@{
    Account = 'tester25'; Character = 'Bilgerat'; NeedsCommit = '4aedf951'
    Seconds = 60
    Patience = 30
    Casts = $false
    Loading = 1 # they give up after ten seconds, so the runner looks at them during the loading screen as well
    Chase = $true
    Helpers = @{}
    Watch = @{ log = $true; own = $true; combat = $true; life = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @(); Observe = @{ name = 'stay'; cond = 'wait'; wait = 34; seconds = 37 } }
    )
    NotProven = 'Mr. Smite above the player during his own fight: that is 6.512', 'Blows that fell behind the loading screen'
    Problem = {
        if ($Packets -notmatch '(?m)^above step=\d+ at=\d+ who=[^\r\n]*?/[5-9]' -and !@(Lines 'combat' 'on=1').Count) { 'nobody above was after the player' }
    }
    Judge = {
        $stay = Step 'stay'
        if (!$stay) { return }
        $c = [cultureinfo]::InvariantCulture
        $looks = @([regex]::Matches($Packets, '(?m)^above step=\d+ at=\d+ who=([^\r\n]*)') | ForEach-Object { , @($_.Groups[1].Value -split ',' | Where-Object { $_ }) })
        $down = @($looks | ForEach-Object { $_ } | Where-Object { [math]::Abs([double]::Parse(($_ -split '/')[-1], $c)) -lt 5 }).Count
        $blows = @(Lines 'log' 'to=Bilgerat' | Where-Object { $_.F.by -ne 'Bilgerat' -and $_.Text -match '^(SWING|SPELL|RANGE)_' })
        $who = ($blows | ForEach-Object { $_.F.by } | Select-Object -Unique) -join ', '
        # Who came down along the way may strike; the client does not tell from how high a blow came.
        Check 'Nobody strikes through the floor' $(if (!$blows.Count) { $true } elseif (!$down) { $false }) $(if ($blows.Count) { "$($blows.Count) blows of $who$(if ($down) { '; somebody had come down' })" } else { 'no blow' })
        $last = if ($looks.Count) { @($looks[-1]) } else { @() }
        $above = @($last | Where-Object { [math]::Abs([double]::Parse(($_ -split '/')[-1], $c)) -ge 5 })
        Check 'They give up, or come down to me' $(if ($looks.Count) { !$above.Count }) $(if ($above.Count) { "still above: $($above -join ', ')" } elseif ($last.Count) { "down here: $($last -join ', ')" } else { 'nobody is after me any more' })
    }
}
