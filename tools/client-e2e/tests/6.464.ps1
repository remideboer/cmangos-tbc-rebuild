# 6.464 A conversation with Shav Cutiss out of a script: his welcome, his advice for a young character, and the trim.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester26'; Character = 'Haircut'; NeedsCommit = 'e1ab3526'; Setting = 'Scripts.Enable'
    Seconds = 110
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Shav Cutiss' @{ F2 = '/run ClientE2E_Choose("What would suit me?")'; F3 = '/run ClientE2E_Choose("About something else...")'; F4 = '/run ClientE2E_Choose("A trim, please.")' }
    Watch = @{ said = 'Shav Cutiss' }
    Steps = @(
        TalkTo 'Shav Cutiss' 'gossip'
        LookFor 'welcome'
        @{ Keys = @('F2'); Every = 3000; Observe = @{ name = 'advice'; cond = 'window'; window = 'gossip'; text = 'You are young, Haircut.'; seconds = 10 } }
        @{ Keys = @('F3'); Every = 3000; Observe = @{ name = 'back'; cond = 'window'; window = 'gossip'; text = 'Welcome, Haircut!'; seconds = 10 } }
        PressOnce 'F4' 'trim' 4
    )
    NotProven = $ClickNotTested, 'The bow of Shav Cutiss', 'A change of the script and .reload scripts'
    Judge = {
        $welcome = Step 'welcome'; $advice = Step 'advice'; $back = Step 'back'; $trim = Step 'trim'
        if (!$welcome) { return }
        $text = "$(TextOf 'gossip' $welcome.To)"; $rows = @(Rows 'gossip' $welcome.To)
        Check 'The welcome has the name of the player' ($text -eq 'Welcome, Haircut! My knife is sharp and my hand is steady. Mostly.') $text
        Check 'There are three choices and the riddle' (@($rows | Where-Object kind -eq 'gossip').Count -eq 3 -and $rows.name -contains "[5] The Barber's Riddle") ($rows.name -join ', ')
        if ($advice) { Check 'The advice is the one for a young character' $advice.Met "$(TextOf 'gossip' $advice.To)" }
        if ($back) { Check 'The other choice goes back to the welcome' $back.Met "$(TextOf 'gossip' $back.To)" }
        if (!$trim) { return }
        $words = @(Lines 'said' 'by=Shav Cutiss;' | Where-Object At -ge $trim.From | ForEach-Object { $_.F.text })
        Check 'After the trim the window closes' ($null -eq (TextOf 'gossip' $trim.To)) "$(TextOf 'gossip' $trim.To)"
        Check 'Shav Cutiss says how it looks' ($words -contains 'There. You look splendid, Haircut.') ($words -join ', ')
    }
}
