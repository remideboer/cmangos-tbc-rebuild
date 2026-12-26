# 6.239 Shadowform: Mind Blast does fifteen percent more.
$enemy = 'Young Stranglethorn Tiger'
$blast = @{ cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Mind Blast'; by = 'by=Embracer'; seconds = 24; setup = 'Mind Blast did not land' }
@{
    Account = 'tester15'; Character = 'Embracer'; NeedsCommit = '0cd5583a'
    Seconds = 170
    Patience = 5 # the tiger can fight on: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack'; F7 = '/cast Mind Blast'; F6 = '/cast Shadow Word: Pain' }
    Watch = @{ log = $true; auras = $true; own = $true; cast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F9', 'W:400'); Every = 900; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 7; seconds = 40; clear = 'F9'; setup = 'no tiger within the range of Mind Blast' } }
        @{ Keys = @('7'); Every = 1700; Observe = $blast + @{ name = 'before' } }
        @{ Keys = @('6'); Every = 1700; Observe = @{ name = 'form'; cond = 'buff'; who = 'player'; spell = 'Shadowform'; seconds = 12; setup = 'no Shadowform' } }
        # Shadowform has an action bar of its own, which is empty.
        @{ Keys = @('F8', 'F7'); Every = 900; Observe = $blast + @{ name = 'after' } }
        # Or the tiger kills the priest after the test, and only a new start of the world brings him back.
        @{ Keys = @('F8', 'F6', 'F7'); Every = 1200; Observe = @{ name = 'end'; cond = 'over'; spare = $true; seconds = 40 } }
    )
    NotProven = 'The exact fifteen percent: two casts differ by some percent', 'That blows hurt less in Shadowform'
    Problem = { $other = OtherAttacker 'Young Stranglethorn Tiger'; if ($other) { $other } }
    Judge = {
        $form = Step 'form'
        if (!$form -or !$form.Met) { return }
        $all = @(Lines 'log' 'SPELL_DAMAGE;spell=Mind Blast;', 'by=Embracer' | ForEach-Object {
            [pscustomobject]@{ At = $_.At; Plain = ($_.F.amount + $_.F.resisted) / $(if ($_.F.crit) { 1.5 } else { 1 }) } })
        $before = First @($all | Where-Object At -le $form.From); $after = First @($all | Where-Object At -gt $form.To)
        $more = if ($before -and $after) { $after.Plain / $before.Plain }
        # 346 to 366 without the form, so two casts can differ by six percent.
        Check 'Mind Blast does about 15% more' $(if ($more) { $more -ge 1.08 -and $more -le 1.23 }) $(if ($more) { '{0:0} before, {1:0} after' -f $before.Plain, $after.Plain })
    }
}
