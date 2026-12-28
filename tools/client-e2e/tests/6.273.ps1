# 6.273 A hunter tames a wolf, buys a place in the stable of Erma, puts the wolf there, takes it back and puts it there again.
# 6.273-relog looks for it after a new login.
. (Join-Path $PSScriptRoot '..\talk.ps1')
$enemy = 'Mangy Wolf'
@{
    Account = 'tester34'; Character = 'Wolftamer'; NeedsCommit = '7ea6af81'
    Place = @{ map = 0; x = -9408; y = 57; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 220
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Erma' @{ F9 = "/target $enemy"; F2 = '/run ClientE2E_Press("PetStablePurchaseButton")'; F3 = '/run ClientE2E_Stable()'; F4 = '/run ClientE2E_Stable(1)' }
    Watch = @{ log = $true; pet = $true; petbar = $true; money = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9', 'W:300'); Every = 900; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no wolf within the range of Tame Beast' } }
        @{ Keys = @('1'); Every = 24000; Observe = @{ name = 'tame'; cond = 'pet'; on = $true; seconds = 70; setup = 'the wolf was not tamed' } }
        @{ Route = , @(-9462, 50); Keys = @('F11'); Every = 1500; Observe = @{ name = 'walk'; cond = 'unit'; who = 'target'; unit = 'Erma'; seconds = 45; setup = 'the character did not come to Erma' } }
        @{ Keys = @('F12'); Every = 2500; Observe = @{ name = 'talk'; cond = 'window'; window = 'stable'; seconds = 15 } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'buy'; cond = 'window'; window = 'stable'; text = '1 places'; seconds = 12 } }
        LookFor 'bought' 2
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'in'; cond = 'pet'; on = $false; seconds = 12 } }
        LookFor 'inside' 3
        @{ Keys = @('F4'); Every = 60000; Observe = @{ name = 'out'; cond = 'pet'; on = $true; seconds = 12 } }
        LookFor 'outside' 3
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'again'; cond = 'pet'; on = $false; seconds = 12 } }
        LookFor 'end' 2
    )
    NotProven = $ClickNotTested, 'The loyalty of the wolf', 'The second place, which costs 5 gold'
    Judge = {
        $talk = Step 'talk'; $buy = Step 'buy'; $bought = Step 'bought'; $in = Step 'in'; $inside = Step 'inside'; $out = Step 'out'; $outside = Step 'outside'; $again = Step 'again'
        if (!$talk) { return }
        Check 'Erma shows her stable' $talk.Met "$((Last @(Lines 'chat' 'alk: ')).Text)"
        if (!$buy) { return }
        Check 'A place can be bought' $buy.Met $(if ($buy.Met) { '1 place' } else { WhyNot 'PetStablePurchaseButton' })
        if (!$bought) { return }
        Check 'and costs 5 silver' ((Paid $talk.To $bought.To) -eq 500) "$(Paid $talk.To $bought.To) copper"
        $pet = Held 'pet' $bought.To; $bar = "$((Held 'petbar' $bought.To).F.names)"
        if (!$in) { return }
        Check 'The wolf goes out of the world' $in.Met $(if ($in.Met) { "$($pet.F.name) is gone" } else { WhyNot 'stable' })
        if (!$inside) { return }
        $row = First @(Rows 'stable' $inside.To | Where-Object kind -eq 'place 1')
        Check 'and is in the first place' ($row -and $row.name -eq $pet.F.name) $(if ($row) { $row.name } else { 'an empty place' })
        if (!$out) { return }
        Check 'It comes back' $out.Met $(if ($out.Met) { (Held 'pet' $out.To).F.name } else { WhyNot 'place 1' })
        if ($outside) {
            Check 'with the same name and the same bar' ((Held 'pet' $outside.To).F.name -eq $pet.F.name -and $bar -and "$((Held 'petbar' $outside.To).F.names)" -eq $bar) "$((Held 'pet' $outside.To).F.name): $((Held 'petbar' $outside.To).F.names)"
        }
        if ($again) { Check 'and can go in again' $again.Met $(if ($again.Met) { 'gone' } else { WhyNot 'stable' }) }
    }
}
