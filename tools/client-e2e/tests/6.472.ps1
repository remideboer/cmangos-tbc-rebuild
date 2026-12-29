# 6.472 Edwin VanCleef does not notice somebody behind the wall of his cabin, and does in front of the open side.
# Then the player runs back behind the cabin, and he comes along around the corner. Captain Greenskin passes there on his round,
# 40 seconds after the login: until then it is quiet, and the first login after a start of the world is the only good one.
$enemy = 'Edwin VanCleef'
@{
    Account = 'tester29'; Character = 'Stowaway'; NeedsCommit = '7b4767fb'
    Seconds = 130
    Patience = 5 # they fight on: no logout, the client is closed
    Casts = $false
    Chase = $true
    Helpers = @{ F8 = '/target Stowaway' } # tells the observer that the way is done
    Watch = @{ log = $true; own = $true; combat = $true; position = $true; life = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'quiet'; cond = 'wait'; wait = 14; seconds = 16 } }
        @{ Route = @(@(-74.5, -830.2), @(-73.5, -822), @(-77.5, -821)); Keys = @(); Observe = @{ name = 'front'; cond = 'fight'; seconds = 40; setup = 'VanCleef did not come; perhaps the walk went another way, see the pictures' } }
        # Back at the first sign of a fight: three men with 60 a blow leave the warrior seven seconds (round 28).
        @{ Route = @(@(-73.5, -822), @(-74.5, -830.2), @(-85, -830)); Keys = @('F8'); Every = 1000; Observe = @{ name = 'back'; cond = 'target'; unit = 'Stowaway'; full = 0; seconds = 25 } }
        @{ Keys = @(); Observe = @{ name = 'along'; cond = 'wait'; wait = 2.5; seconds = 4 } }
    )
    NotProven = 'That they do not walk through the wall and do not sink into the deck on the screen; see the pictures', 'That VanCleef notices the player at all, when he does not come: that is INCONCLUSIVE'
    Judge = {
        $quiet = Step 'quiet'; $front = Step 'front'; $along = Step 'along'
        if (!$quiet) { return }
        $who = { param($from, $to) @(Lines 'log' 'to=Stowaway' | Where-Object { $_.At -gt $from -and $_.At -le $to -and $_.F.by -ne 'Stowaway' } | ForEach-Object { $_.F.by } | Select-Object -Unique) }
        $early = & $who 0 $quiet.To
        $fought = @(Lines 'combat' 'on=1' | Where-Object { $_.At -le $quiet.To }).Count
        Check 'Nobody attacks behind the cabin' (!$early.Count -and !$fought) "$(if ($early.Count) { $early -join ', ' } elseif ($fought) { 'in a fight' } else { 'fourteen seconds of rest' })"
        if (!$front) { return }
        if (!$front.Met) { Check 'At the open side VanCleef attacks' $null 'he did not come'; return }
        $came = & $who $front.From ([double]::MaxValue)
        Check 'At the open side VanCleef attacks' $(if ($came -contains 'Edwin VanCleef') { $true }) ($came -join ', ')
        if ($along) { CheckFollowed 'front' 'along' } else { Check 'They come along to the end of the way' $null 'the player did not get back' }
    }
}
