# 6.421 The pet and the companion each follow their own orders. Run it after 6.206, which tames the tiger; 6.420 does too.
# Row 6.489: the wild tiger that was tamed is back after an hour, and the own one is still there (D-90).
$enemy = 'Young Stranglethorn Tiger'
@{
    Account = 'tester15'; Character = 'Tamer'; NeedsCommit = 'bf84de33'
    Seconds = 200
    Patience = 5 # the wild tiger can fight on: no logout, the client is closed
    Casts = $false
    # What Attack (1), Stay (3) and Passive (10) in the menu of the portrait send. The pet gets its orders as from its bar.
    Helpers = @{
        F2 = '/say .companion summon Outfitter'
        F3 = "/run SendAddonMessage('CompanionBar','Action;1;10;0','WHISPER',UnitName('player'))`n/petpassive"
        F4 = "/run SendAddonMessage('CompanionBar','Action;1;3;0','WHISPER',UnitName('player'))"
        F5 = "/run SendAddonMessage('CompanionBar','Action;1;1;'..(UnitGUID('target') or 0),'WHISPER',UnitName('player'))"
        F7 = '/petattack'
        F8 = "/petfollow`n/petpassive"
        F9 = "/target $enemy"
    }
    # Cat is the name that the server gives a tamed tiger.
    Watch = @{ log = $true; chat = $true; pet = $true; petbar = $true; portrait = $true; ally = 'Outfitter', 'Cat'; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F3'); Every = 1000; Observe = @{ name = 'calm'; cond = 'wait'; wait = 2.5; seconds = 4 } }
        # The tamed one is back in the wild after an hour (spawntimesecs 3600 in the database of the lab), 18 yards away; the next one is at 54.
        @{ Keys = @('F9'); Every = 900; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 60; clear = 'F9'; setup = 'no wild tiger within the range of Tame Beast' } }
        @{ Keys = @('F4'); Every = 1000; Observe = @{ name = 'stay'; cond = 'wait'; wait = 2.5; seconds = 4 } }
        @{ Keys = @('F7'); Every = 2500; Observe = @{ name = 'tiger'; cond = 'ally'; kind = 'SWING_'; by = 'by=Cat'; to = "to=$enemy"; seconds = 20 } }
        @{ Keys = @(); Observe = @{ name = 'first'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @('F8'); Every = 1000; Observe = @{ name = 'back'; cond = 'wait'; wait = 4; seconds = 6 } }
        @{ Keys = @('F5'); Every = 2500; Observe = @{ name = 'warrior'; cond = 'ally'; kind = 'SWING_'; by = 'by=Outfitter'; to = "to=$enemy"; seconds = 20 } }
        @{ Keys = @(); Observe = @{ name = 'second'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @('F3'); Every = 1000; Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'That no second wild tiger stands there (6.489)', 'A click on the menu of the portrait of Outfitter; the script sends what that menu sends', 'A click on the pet bar; the script gives the same orders with /petattack and /petfollow'
    Problem = {
        $stay = Step 'stay'; $warrior = Step 'warrior'
        if ($stay -and "$((Held 'pet' $stay.To).F.name)" -ne 'Cat') { 'the pet is not the tiger of 6.206 or 6.420' }
        elseif (@(Lines 'pet' 'name=Cat;health=0;').Count) { 'the tiger died' }
        elseif ($warrior -and !$warrior.Met -and @(Lines 'death' $enemy).Count) { 'the wild tiger died before the turn of Outfitter' }
    }
    Judge = {
        $select = Step 'select'
        if ($select -and $select.Met) {
            $own = (Held 'pet' $select.To).F.name
            Check '6.489: the wild tiger is back, and the own one is still there' ($own -eq 'Cat') "a wild one within range, own pet $own"
        }
        $tiger = Step 'tiger'; $first = Step 'first'; $back = Step 'back'; $warrior = Step 'warrior'; $second = Step 'second'
        if (!$tiger) { return }
        $blows = { param($who, $from, $to) @(Lines 'ally' "by=$who", "to=$enemy" | Where-Object { $_.At -gt $from -and $_.At -le $to }).Count }
        $whole = { param($step)
            $bar = Held 'petbar' $step.To; $window = Held 'portrait' $step.To
            (Held 'pet' $step.To).F.name -eq 'Cat' -and $window.F.name -eq 'Cat' -and $window.F.bar -eq 1 -and [bool] "$($bar.F.names)" -and $bar.F.level -in 30, 31
        }
        Check 'On the order for the pet the tiger attacks' $tiger.Met "$(& $blows 'Cat' $tiger.From $tiger.To) blows"
        if (!$tiger.Met -or !$first) { return }
        $idle = & $blows 'Outfitter' 0 $first.To
        Check 'and Outfitter, on Stay, does not' ($idle -eq 0) "$idle blows"
        Check 'The pet bar is of the tiger then' (& $whole $first) "$((Held 'petbar' $first.To).Text)"
        if (!$back -or !$warrior) { return }
        Check 'On its own order Outfitter attacks' $warrior.Met "$(& $blows 'Outfitter' $warrior.From $warrior.To) blows"
        if (!$warrior.Met -or !$second) { return }
        # A blow that was under way when the tiger was called back does not count.
        $still = & $blows 'Cat' ($back.From + 2) $second.To
        Check 'and the tiger, called back, does not' ($still -eq 0) "$still blows"
        Check 'The pet bar is still of the tiger' (& $whole $second) "$((Held 'petbar' $second.To).Text)"
    }
}
