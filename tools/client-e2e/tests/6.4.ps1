# 6.4 Revenge: the button is dark, lights up after the player dodges, parries or blocks, goes out by itself and after use.
@{
    Account = 'tester3'; Character = 'Revenge'; NeedsCommit = '6409fd70'
    Place = @{ map = 0; x = -9663.0; y = -9.6; radius = 5; fix = 'Only a new start of the world puts the character back.' }
    Loading = 6 # the bandit comes by itself
    Seconds = 300
    Patience = 30
    # F8 keeps the bandit alive: a character that is hit starts to strike back by itself.
    Helpers = @{ F9 = '/targetenemy'; F8 = '/stopattack'; F7 = '/startattack' }
    Watch = @{ button = 3; log = $true; cast = $true; own = $true; enemy = 'Defias Bandit' }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = 'Defias Bandit'; full = 0; seconds = 30; clear = 'F9'; setup = 'no bandit' } }
        # Form 2 of a warrior below level 30 is Defensive Stance.
        @{ Keys = @('2'); Every = 1200; Observe = @{ name = 'stance'; cond = 'stance'; form = 2; seconds = 10; setup = 'no Defensive Stance' } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'attacked'; cond = 'log'; kind = 'SWING_'; by = 'by=Defias Bandit'; seconds = 30; setup = 'the bandit did not attack' } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'avoid'; cond = 'avoided'; seconds = 60; setup = 'no dodge, parry or block within 60 s' } }
        # Another dodge starts the time again.
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'expire'; cond = 'dark'; button = 3; seconds = 25 } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'avoid again'; cond = 'avoided'; seconds = 60; setup = 'no second dodge, parry or block within 60 s' } }
        @{ Keys = @('3'); Every = 300; Observe = @{ name = 'use'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Revenge'; by = 'by=Revenge'; seconds = 4 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1.5; seconds = 4 } }
        # Not judged: a dead bandit lets the character log out.
        @{ Keys = @('F7', '3'); Every = 1200; Observe = @{ name = 'finish'; cond = 'over'; spare = $true; seconds = 60 } }
    )
    NotProven = 'The words "Dodge", "Parry" and "Block" on the screen: they are read from the combat log',
        'Each of the three on its own: the test takes the first that comes'
    Problem = { OtherAttacker 'Defias Bandit' }
    Judge = {
        $avoided = @(Lines 'log' 'SWING_', 'to=Revenge' | Where-Object { $_.F.how -in 'DODGE', 'PARRY', 'BLOCK' -or $_.F.blocked -gt 0 })
        CheckReactive $avoided 'Revenge'
    }
}
