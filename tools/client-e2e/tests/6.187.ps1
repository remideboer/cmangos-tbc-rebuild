# 6.187 A Wildthorn Lurker hides: nobody sees it from 35 yards, and it appears when the player is close.
$enemy = 'Wildthorn Lurker'
@{
    Account = 'tester13'; Character = 'Lookout'; NeedsCommit = '6dba1d82'
    Seconds = 130
    Patience = 5 # the lurker is in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F9 = "/target $enemy"; F8 = '/startattack' }
    Watch = @{ log = $true; combat = $true; who = $true; own = $true; near = $true; position = $true; enemy = $enemy }
    Steps = @(
        # /target takes everything of this name that the client knows, also behind the player.
        @{ Keys = @('F9'); Every = 900; Observe = @{ name = 'hidden'; cond = 'wait'; wait = 20; seconds = 24 } }
        @{ Keys = @('F9', 'W:400'); Every = 1300; Observe = @{ name = 'seen'; cond = 'unit'; who = 'target'; unit = $enemy; seconds = 45; setup = 'no Wildthorn Lurker on the way' } }
        @{ Keys = @('F9', 'F8'); Every = 1300; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = $enemy; seconds = 15 } }
        @{ Keys = @('F8'); Every = 1300; Observe = @{ name = 'blow'; cond = 'damaged'; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'That it is no longer transparent after the first blow; see the pictures'
    Problem = { OtherAttacker $definition.Watch.enemy }
    Judge = {
        $enemy = $definition.Watch.enemy
        $hidden = Step 'hidden'; $seen = Step 'seen'; $fight = Step 'fight'
        if (!$hidden) { return }
        $early = First @(Lines 'who' "name=$enemy" | Where-Object { $_.At -le $hidden.To })
        Check 'From 35 yards there is no Lurker' (!$early) $(if ($early) { 'seen at {0:0} s' -f $early.At } else { 'nobody to select' })
        if (!$seen -or !$seen.Met) { return }
        # Four steps of 2.8 yards leave less than 24 of the 35, also when it has walked 5 yards towards the player.
        Check 'It appears when I am close' ($seen.To - $seen.From -ge 4) ('{0:0} s after the first step' -f ($seen.To - $seen.From))
        if ($fight) { Check 'and fights' $fight.Met $(if ($fight.Met) { 'it strikes' } else { 'no blow' }) }
    }
}
