# 6.523 Who rides into the inn of Goldshire stands on the ground there, the companion too, and stays on foot outside.
# 6.524: inside, Travel Pony cannot be cast.
$friend = 'Outrider'
@{
    Account = 'tester23'; Character = 'Donkeyrider'; NeedsCommit = 'c79f2f57'
    # The covered porch of the inn is indoors and four yards wide, straight to the right of this spot.
    Place = @{ map = 0; x = -9458.8; y = 62; radius = 1.5; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 130
    Patience = 30
    Company = $true
    Helpers = @{ F2 = "/say .companion summon $friend" }
    Watch = @{ auras = $true; position = $true; cast = $true; chat = $true; place = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 16; seconds = 19 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'companion was not summoned' } }
        @{ Keys = @('1'); Every = 8000; Observe = @{ name = 'mount'; cond = 'buff'; who = 'player'; spell = 'Travel Pony'; seconds = 30; setup = 'no pony, see 6.430' } }
        @{ Keys = @(); Observe = @{ name = 'sit'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        # Seventeen yards on the pony and five on foot.
        @{ Keys = @('E:2600'); Every = 60000; Observe = @{ name = 'in'; cond = 'wait'; wait = 6; seconds = 8 } }
        # The spell takes three seconds.
        @{ Keys = @('1'); Every = 60000; Observe = @{ name = 'again'; cond = 'wait'; wait = 4.5; seconds = 7 } }
        @{ Keys = @('Q:3500'); Every = 60000; Observe = @{ name = 'out'; cond = 'wait'; wait = 7; seconds = 9 } }
    )
    NotProven = 'The pony under the companion: the world says so, see the pictures', 'Another building than this inn'
    Problem = {
        $in = Step 'in'
        if ($in -and !(Lines 'place' 'inside=1')) { 'the client never had the character indoors' }
    }
    Judge = {
        $friend = 'Outrider'
        $in = Step 'in'; $again = Step 'again'; $out = Step 'out'
        if (!$in) { return }
        $door = First @(Lines 'place' 'inside=1' | Where-Object At -gt $in.From)
        if (!$door) { return }
        $pony = First @(Spans 'buffs' 'Travel Pony')
        $rode = $pony -and (Held 'place' ($in.From - 0.1)).F.rides -eq 1
        $late = if ($pony -and $pony.To) { $pony.To - $door.At }
        # The client tells where it is twice a second.
        Check '6.523: indoors the player gets off the pony' $(if (!$rode) { $null } elseif ($null -eq $late) { $false } else { $late -ge -0.6 -and $late -le 2 }) $(if ($null -ne $late) { '{0:0.0} s after the door' -f $late } else { 'still on it' })
        Check '6.523: and the client shows nobody in the saddle' $(if ($rode) { (Held 'place' $in.To).F.rides -eq 0 }) (Held 'place' $in.To).Text
        $sat = Last @(Company 'sit' | Where-Object { $_.Who[$friend] }); $stood = Last @(Company 'in' | Where-Object { $_.Who[$friend] })
        Check '6.523: the companion gets off too' $(if ($sat -and $stood -and $sat.Who[$friend].Mount) { !$stood.Who[$friend].Mount }) $(if ($sat -and $stood) { "mount $($sat.Who[$friend].Mount), indoors $($stood.Who[$friend].Mount)" } else { 'the world was not asked' })
        if (!$again) { return }
        $inside = (Held 'place' $again.From).F.inside -eq 1 -and (Held 'place' $again.To).F.inside -eq 1
        $new = @(Spans 'buffs' 'Travel Pony' | Where-Object { $_.From -gt $again.From -and $_.From -le $again.To })
        $said = First @(Lines 'error' | Where-Object { $_.At -ge $again.From -and $_.At -le $again.To })
        Check '6.524: indoors Travel Pony is refused' $(if ($inside) { [bool] ($said -and $said.Text -match "outside|outdoors|can't mount here" -and !$new.Count) }) $(if ($new.Count) { 'on the pony' } elseif ($said) { $said.Text } else { 'no message' })
        if (!$out) { return }
        $open = (Held 'place' $out.To).F.inside -eq 0
        Check '6.523: outside the player stays on foot' $(if ($open -and $rode -and !$new.Count) { (Held 'place' $out.To).F.rides -eq 0 -and !@(Spans 'buffs' 'Travel Pony' | Where-Object From -gt $out.From).Count }) (Held 'place' $out.To).Text
    }
}
