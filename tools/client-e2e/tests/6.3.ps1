# 6.3 Overpower: the button is dark, lights up after "Dodge" of the dummy, goes out by itself and after use.
$dummy = 'Theramore Combat Dummy'
@{
    Account = 'tester3'; Character = 'Overpower'; NeedsCommit = '6409fd70'
    Place = @{ map = 1; x = -3689.5; y = -4506.0; radius = 5; fix = 'Only a new start of the world puts the character back.' }
    Walk = @{ key = 0x57; x = -3688.0; hold = 80 }
    Seconds = 620
    Patience = 40 # until the dummy is whole again and the client may log out
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack' }
    Watch = @{ button = 2; log = $true; cast = $true; enemy = $dummy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $dummy; full = 90; range = 2; seconds = 45; clear = 'F9'; setup = 'no dummy in melee range' } }
        @{ Keys = @('F7'); Every = 700; Observe = @{ name = 'swing'; cond = 'log'; kind = 'SWING_'; by = 'by=Overpower'; seconds = 15; setup = 'no swing at the dummy' } }
        # About 1 swing in 28, and a swing every 1.3 seconds: 36 seconds on average, more than 240 once in 700 runs.
        @{ Keys = @(); Observe = @{ name = 'dodge'; cond = 'log'; kind = 'SWING_MISSED'; by = 'by=Overpower'; how = 'how=DODGE'; seconds = 240; setup = 'no dodge within 240 s' } }
        @{ Keys = @(); Observe = @{ name = 'expire'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @(); Observe = @{ name = 'dodge again'; cond = 'log'; kind = 'SWING_MISSED'; by = 'by=Overpower'; how = 'how=DODGE'; seconds = 240; setup = 'no second dodge within 240 s' } }
        @{ Keys = @('2'); Every = 300; Observe = @{ name = 'use'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Overpower'; by = 'by=Overpower'; seconds = 4 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'The word "Dodge" above the dummy: the dodge is read from the combat log', 'Overpower against an enemy that fights back'
    Judge = {
        CheckReactive @(Lines 'log' 'by=Overpower', 'to=Theramore Combat Dummy', 'how=DODGE') 'Overpower'
    }
}
