# 6.440 Makasgar answers a wave: his words come from content/scripts/makasgar.lua. The world needs Scripts.Enable = 1.
@{
    Account = 'tester26'; Character = 'Scripted'; NeedsCommit = 'd5f4e218'
    Seconds = 70
    Patience = 30
    Casts = $false
    Helpers = @{ F8 = '/wave'; F9 = '/target Makasgar' }
    Watch = @{ said = $true; who = $true; combat = $true; log = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F9'); Every = 900; Observe = @{ name = 'select'; cond = 'unit'; who = 'target'; unit = 'Makasgar'; seconds = 15; setup = 'no Makasgar' } }
        @{ Keys = @('F8'); Every = 600000; Observe = @{ name = 'wave'; cond = 'said'; text = 'by=Makasgar'; seconds = 8 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'That he waves too: the client tells an add-on nothing of a gesture; see the pictures'
    Problem = { if (@(Lines 'combat' 'on=1').Count) { 'Makasgar already fought' } }
    Judge = {
        $wave = Step 'wave'
        if (!$wave) { return }
        $words = @(Lines 'said' 'by=Makasgar;' | ForEach-Object { $_.F.text })
        $before = @(Lines 'said' 'by=Makasgar;' | Where-Object { $_.At -lt $wave.From }).Count
        # Silence also comes from a world that runs without scripts: then the case has not been tried.
        Check 'Makasgar greets me by name' $(if ($before) { $false } elseif ($wave.Met) { $words[0] -ceq 'Makasgar see you, Scripted. Come closer, mon.' } else { $false }) $(if ($words.Count) { $words -join ' | ' } else { 'nothing; does the world run with Scripts.Enable = 1?' })
    }
}
