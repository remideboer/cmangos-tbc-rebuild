# 6.185 Food: the buff comes, and it goes when the character moves.
@{
    Account = 'tester13'; Character = 'Skulker'; NeedsCommit = '676370af'
    Place = @{ map = 1; x = -3693.1; y = -4506; radius = 5; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 60
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/use Smoked Talbuk Venison' }
    Watch = @{ auras = $true; bag = @(27854); position = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 6000; Observe = @{ name = 'eat'; cond = 'buff'; who = 'player'; spell = 'Food'; seconds = 35 } }
        @{ Keys = @(); Observe = @{ name = 'sit'; cond = 'wait'; wait = 4; seconds = 6 } }
        @{ Keys = @('Q:250'); Every = 60000; Observe = @{ name = 'up'; cond = 'faded'; who = 'player'; spell = 'Food'; seconds = 6 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1.7; seconds = 4 } }
    )
    NotProven = 'That the health rises: the rogue is whole', 'That it sits; see the pictures', 'The horse that goes in the sea'
    Judge = {
        $eat = Step 'eat'; $sit = Step 'sit'; $up = Step 'up'; $food = First @(Spans 'buffs' 'Food')
        Check 'Eating gives the buff' $(if ($eat) { $eat.Met }) $(if ($eat -and $eat.Met) { 'yes' } else { 'no' })
        if (!$food) { return }
        Check 'It stays while the rogue sits' $(if ($sit) { !$food.To -or $food.To -gt $sit.To - 0.2 })
        $moved = @(Lines 'position' | Where-Object { $up -and $_.At -gt $up.From }).Count
        Check 'It goes with the first step' $(if ($up -and $up.Met) { $true } elseif ($up -and $moved) { $false }) $(if ($food.To -and $up) { '{0:0.0} s' -f ($food.To - $up.From) } else { 'it stayed' })
        $bags = @(Lines 'bag')
        Check 'One piece is eaten' $(if ($bags.Count) { $bags[0].F.i27854 - $bags[-1].F.i27854 -eq 1 }) "$($bags[0].F.i27854) to $($bags[-1].F.i27854)"
    }
}
