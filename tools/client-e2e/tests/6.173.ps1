# 6.173 A druid that logged out as a cat comes back as one. Right after 6.172.
@{
    Account = 'tester12'; Character = 'Shifter'; NeedsCommit = '676370af'
    Seconds = 40
    Patience = 30
    Casts = $false
    Helpers = @{}
    Watch = @{ powerType = $true; sheet = $true; rage = $true; previous = $true; forms = $true }
    Steps = @( @{ Keys = @(); Observe = @{ name = 'look'; cond = 'wait'; wait = 16; seconds = 20 } } )
    NotProven = 'The look of the cat; see the picture'
    Problem = {
        $before = First (Lines 'previous')
        if (!$before -or $before.F.character -ne 'Shifter') { 'the last login was another character: run 6.172 first' }
    }
    Judge = {
        $look = Step 'look'; $power = Held 'powertype' $look.To; $sheet = Held 'sheet' $look.To; $bar = Held 'rage' $look.To
        Check 'It has an energy bar' $(if ($power) { $power.F.kind -eq 3 }) "kind $($power.F.kind)"
        Check 'that is full' $(if ($bar) { $bar.F.now -eq 100 }) "$($bar.F.now)"
        Check 'It strikes every second' $(if ($sheet) { $sheet.F.speed -eq 100 }) "$($sheet.F.speed / 100.0) s"
    }
}
