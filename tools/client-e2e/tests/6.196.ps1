# 6.196 With Scorch, for more casts, and a companion: alone the mage lives for some 15 seconds. An enemy six levels higher resists about half of the spells and attacks all the same. 6.197: its blows are frost, and Frost Ward takes them.
$enemy = 'Lesser Water Elemental'
@{
    Account = 'tester14'; Character = 'Stoker'; NeedsCommit = '676370af'
    Seconds = 145
    Patience = 5 # the elemental fights on: no logout, the client is closed
    Helpers = @{ F2 = '/say .companion Diver'; F7 = '/petattack'; F9 = "/target $enemy" }
    Watch = @{ log = $true; chat = $true; cast = $true; auras = $true; own = $true; combat = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 35; setup = 'companion was not summoned' } }
        @{ Keys = @('2'); Every = 2500; Observe = @{ name = 'ward'; cond = 'buff'; who = 'player'; spell = 'Frost Ward'; seconds = 12; setup = 'no Frost Ward' } }
        @{ Keys = @('F9', 'W:200'); Every = 600; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 3; seconds = 30; clear = 'F9'; setup = 'no elemental in range' } }
        # The last press of F9 can take another one, further off; this one has to be in range for the whole fight.
        @{ Keys = @(); Observe = @{ name = 'rest'; cond = 'wait'; wait = 1; seconds = 3 } }
        @{ Keys = @('W:400'); Every = 600; Observe = @{ name = 'reach'; cond = 'reach'; range = 3; seconds = 15; setup = 'the elemental stayed out of range' } }
        @{ Keys = @('W:300', 'F7'); Every = 400; Observe = @{ name = 'closer'; cond = 'wait'; wait = 2.4; seconds = 4 } }
        @{ Keys = @('3', '3', 'F7'); Every = 500; Observe = @{ name = 'burn'; cond = 'wait'; wait = 22; seconds = 25 } }
    )
    NotProven = 'The exact chance: that needs hundreds of casts', 'The word Resist above the enemy; see the pictures'
    Problem = {
        $tries = @(Lines 'log' 'spell=Scorch', 'by=Stoker' | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' })
        $other = OtherAttacker 'Lesser Water Elemental'
        if ($other) { $other } elseif ($tries.Count -lt 5) { "only $($tries.Count) casts arrived" }
    }
    Judge = {
        $tries = @(Lines 'log' 'spell=Scorch', 'by=Stoker' | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' })
        $no = @($tries | Where-Object { $_.F.how -eq 'RESIST' })
        # With an even chance, none of eight comes once in 256 times.
        Check '6.196 A part of the spells is resisted' $(if ($no.Count -and $no.Count -lt $tries.Count) { $true } elseif ($tries.Count -ge 8) { $false }) "$($no.Count) of $($tries.Count)"
        $blows = @(Lines 'log' 'SWING_', 'by=Lesser Water Elemental', 'to=Stoker')
        Check '6.196 The elemental attacks' $(if ($blows.Count) { $true } elseif ($tries.Count -ge 6) { $false }) "$($blows.Count) blows"
        $hits = @($blows | Where-Object { $_.Text -like 'SWING_DAMAGE*' }); $first = First @($blows | Where-Object { $_.Text -match '^SWING_DAMAGE|ABSORB' })
        Check '6.197 Frost Ward takes the first blow' $(if ($first) { $first.F.absorbed -gt 0 -or $first.F.how -eq 'ABSORB' }) $first.Text
        Check '6.197 The blows are frost' $(if ($hits.Count) { !@($hits | Where-Object { $_.F.school -ne 16 }).Count }) "$($hits.Count) hits, school $(($hits | ForEach-Object { $_.F.school } | Select-Object -Unique) -join ', ')"
    }
}
