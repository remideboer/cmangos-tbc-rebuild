# 6.326 A quartermaster refuses somebody without the reputation: a message, no item and no money gone.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester12'; Character = 'Stranger'; NeedsCommit = 'e1ab3526'
    Seconds = 80
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Quartermaster Endarin' @{ F2 = '/run ClientE2E_Buy("Plans: Flamebane Bracers")' }
    Watch = @{ money = $true; bag = @(23601) }
    Steps = @(
        TalkTo 'Quartermaster Endarin' 'merchant'
        @{ Keys = @(); Observe = @{ name = 'offer'; cond = 'entry'; window = 'merchant'; entry = 'Plans: Flamebane Bracers'; seconds = 10; setup = 'the plans are not in the window' } }
        PressOnce 'F2' 'buy' 5
    )
    NotProven = $ClickNotTested, 'The click on the item in the window: the test calls the function that this click calls'
    Problem = { if ((Step 'buy') -and !(Pressed 'Plans: Flamebane Bracers')) { "nothing was asked: $(WhyNot 'Plans: Flamebane Bracers')" } }
    Judge = {
        $buy = Step 'buy'
        if (!$buy) { return }
        $told = @($lines | Where-Object { $_.Kind -in 'error', 'chat' -and $_.At -ge $buy.From -and $_.At -le $buy.To -and $_.Text -notlike 'Talk: *' } | ForEach-Object Text)
        Check 'A message says that the reputation is too low' (@($told | Where-Object { $_ -match 'reputation' }).Count -gt 0) $(if ($told.Count) { $told -join ', ' } else { 'no message at all' })
        Check 'The money stays' ((Paid $buy.From $buy.To) -eq 0) "$(Paid $buy.From $buy.To) copper"
        Check 'The plans are not in the bags' ((Held 'bag' $buy.To).F.i23601 -eq 0) "$((Held 'bag' $buy.To).Text)"
    }
}
