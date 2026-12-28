# 6.474 The enemies in the cave of the Valley of Trials follow somebody who runs away around corners and up a slope (D-59).
$enemy = 'Vile Familiar'
@{
    Account = 'tester34'; Character = 'Caver'; NeedsCommit = '7b4767fb'
    Place = @{ map = 1; x = -93.5; y = -4294.8; radius = 6; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 150
    Patience = 5 # they fight on: no logout, the client is closed
    Casts = $false
    Chase = $true
    Helpers = @{ F8 = '/target Caver' } # tells the observer that the way is done
    Watch = @{ log = $true; own = $true; combat = $true; position = $true; life = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'attacked'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; to = 'to=Caver'; seconds = 75; setup = 'no familiar came' } }
        # Forty yards, and five up.
        @{ Route = @(@(-106.7, -4288), @(-132, -4282.4)); Keys = @('F8'); Every = 1000; Observe = @{ name = 'away'; cond = 'target'; unit = 'Caver'; full = 0; seconds = 40 } }
        @{ Keys = @(); Observe = @{ name = 'along'; cond = 'wait'; wait = 6; seconds = 8 } }
    )
    NotProven = 'That they walk over the floor on the screen, and not through a wall; see the pictures', 'The longer ways through the cave'
    Judge = {
        $came = Step 'attacked'
        if (!$came -or !$came.Met) { return }
        if (Step 'along') { CheckFollowed 'attacked' 'along' } else { Check 'They come along to the end of the way' $null 'the player did not get there' }
    }
}
