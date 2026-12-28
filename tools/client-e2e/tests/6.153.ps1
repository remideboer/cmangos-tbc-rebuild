# 6.153 Loganaar takes the talents back for 1 gold, and asks 5 gold the next time. Nature's Grasp is a talent with a line in the book.
. (Join-Path $PSScriptRoot '..\talk.ps1')
$ask = 'I wish to unlearn'; $sure = 'Yes. I do'
$learn = '/run for i=1,GetNumTalents(1)do if GetTalentInfo(1,i)=="Nature''s Grasp"then LearnTalent(1,i)end end'
@{
    Account = 'tester12'; Character = 'Respec'; NeedsCommit = '7ea6af81'
    Seconds = 150
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Loganaar' @{ F2 = $learn; F3 = "/run ClientE2E_Choose(`"$ask`")"; F4 = "/run ClientE2E_Choose(`"$sure`")"; F5 = '/run ClientE2E_Press("StaticPopup1Button1")' }
    Watch = @{ money = $true; talents = $true; known = , "Nature's Grasp" }
    Steps = @(
        @{ Keys = @('F2'); Every = 3000; Observe = @{ name = 'talent'; cond = 'known'; spell = "Nature's Grasp"; seconds = 20; setup = "Nature's Grasp was not learned" } }
        LookFor 'before' 5
        TalkTo 'Loganaar' 'gossip'
        # The client may give the only answer of the second conversation by itself.
        @{ Keys = @('F3', 'F4'); Every = 3000; Observe = @{ name = 'price'; cond = 'window'; window = 'popup'; seconds = 14 } }
        PressOnce 'F5' 'after' 7
        TalkTo 'Loganaar' 'gossip' '2'
        @{ Keys = @('F3', 'F4'); Every = 3000; Observe = @{ name = 'price2'; cond = 'window'; window = 'popup'; seconds = 14 } }
        LookFor 'end' 2
    )
    NotProven = $ClickNotTested, 'The choice of the talent in the talent window; the script calls the same function'
    Problem = {
        $price = Step 'price'
        if ($price -and $price.Met -and (TextOf 'popup' $price.To) -match 'cost=50000') { 'the talents were taken back before: only a new start of the world makes it 1 gold again' }
    }
    Judge = {
        $before = Step 'before'; $price = Step 'price'; $after = Step 'after'; $price2 = Step 'price2'; $end = Step 'end'
        if (!$before) { return }
        if (!$price) { return }
        Check 'The question names 1 gold' ($price.Met -and (TextOf 'popup' $price.To) -match 'cost=10000$') $(if ($price.Met) { TextOf 'popup' $price.To } else { WhyNot $ask })
        if (!$after) { return }
        $was = Held 'talents' $before.To; $now = Held 'talents' $after.To
        Check 'All points are free again' ($now.F.free -eq 61 -and $now.F.spent -eq 0) "$($was.Text), then $($now.Text)"
        Check "Nature's Grasp is gone from the book" (!"$((Held 'known' $after.To).F.names)") "$((Held 'known' $after.To).Text)"
        Check 'It costs 1 gold' ((Paid $before.To $after.To) -eq 10000) "$(Paid $before.To $after.To) copper"
        if (!$price2 -or !$end) { return }
        Check 'The next time he asks 5 gold' ($price2.Met -and (TextOf 'popup' $end.To) -match 'cost=50000$') "$(TextOf 'popup' $end.To)"
    }
}
