# 6.4 Revenge: the button is dark, lights up after the player dodges, parries or blocks, goes out by itself, and using it does not put it out.
@{
    Account = 'tester3'; Character = 'Revenge'; NeedsCommit = 'a8938cba' # before that the old stance stayed on as well
    Place = @{ map = 0; x = -9663.0; y = -9.6; radius = 5; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 300
    Patience = 30
    # F6: without rage the button stays dark, and small blows give hardly any. F8 keeps the bandit alive: a character that is hit starts to strike back by itself.
    Helpers = @{ F9 = '/target Defias Bandit'; F8 = '/stopattack'; F7 = '/startattack'; F6 = '/cast Bloodrage' }
    Watch = @{ button = 3; stance = $true; plates = $true; log = $true; cast = $true; own = $true; enemy = 'Defias Bandit' }
    Steps = @(
        # First, out of the fight: a stun of the bandit refuses the key. Form 2 of a warrior is Defensive Stance.
        @{ Keys = @('2'); Every = 1500; Observe = @{ name = 'stance'; cond = 'stance'; form = 2; seconds = 30; setup = 'no Defensive Stance' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = 'Defias Bandit'; full = 0; seconds = 30; clear = 'F9'; setup = 'no bandit' } }
        # The bandit sees a level 20 from 8 yards.
        @{ Keys = @('W:300', 'F8'); Every = 600; Observe = @{ name = 'attacked'; cond = 'log'; kind = 'SWING_'; by = 'by=Defias Bandit'; seconds = 40; setup = 'the bandit did not attack' } }
        # Nobody parries or blocks what comes from behind.
        @{ Keys = @('A:100', 'F8'); Every = 500; After = 1800; Observe = @{ name = 'face'; cond = 'ahead'; seconds = 30; setup = 'could not turn to the bandit' } }
        @{ Keys = @('F8', 'F6'); Every = 1500; Observe = @{ name = 'avoid'; cond = 'avoided'; seconds = 60; setup = 'no dodge, parry or block within 60 s' } }
        # Another dodge starts the time again.
        @{ Keys = @('F8', 'F6'); Every = 1500; Observe = @{ name = 'expire'; cond = 'dark'; button = 3; seconds = 40 } }
        @{ Keys = @('F8', 'F6'); Every = 1500; Observe = @{ name = 'avoid again'; cond = 'avoided'; seconds = 60; setup = 'no second dodge, parry or block within 60 s' } }
        @{ Keys = @('3'); Every = 300; Observe = @{ name = 'use'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Revenge'; by = 'by=Revenge'; seconds = 4 } }
        @{ Keys = @('F8'); Every = 700; Observe = @{ name = 'after'; cond = 'wait'; wait = 4.5; seconds = 7 } }
        # Not judged: a dead bandit lets the character log out.
        @{ Keys = @('F7', '3'); Every = 1200; Observe = @{ name = 'finish'; cond = 'over'; spare = $true; seconds = 60 } }
    )
    NotProven = 'The words "Dodge", "Parry" and "Block" on the screen: they are read from the combat log',
        'Each of the three on its own: the test takes the first that comes'
    Problem = {
        $other = OtherAttacker 'Defias Bandit'
        $on = First (Lines 'stance' 'form=2;active=Defensive Stance')
        $lost = First @(Lines 'stance' | Where-Object { $on -and $_.At -gt $on.At -and $_.F.active -ne 'Defensive Stance' })
        if ($other) { $other } elseif (!$on -or $lost) { 'the client did not show Defensive Stance during the test' }
    }
    Judge = {
        $avoided = @(Lines 'log' 'SWING_', 'to=Revenge' | Where-Object { $_.F.how -in 'DODGE', 'PARRY', 'BLOCK' -or $_.F.blocked -gt 0 })
        CheckReactive $avoided 'Revenge' -Stays
    }
}
