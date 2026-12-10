package org.kadampabookings.kbs.cli.ui;

import org.kadampabookings.kbs.cli.writescope.WriteSweep;

/**
 * Whether a write run may be offered at all, and what the window must say before it sends anything.
 *
 * <h3>Why a button needs more than the command line does</h3>
 *
 * <p>{@code write-sweep} will not run without {@code --confirm-writes}, typed by hand, every time. That
 * flag is not bureaucracy: it is the only thing between a half-remembered command and 307 real
 * statements on a shared server, each one recorded in the server's own refusal log where somebody else
 * is watching for real problems. A button has none of that friction — it is one click from wherever the
 * pointer already is — so the window has to put the friction back, and it must put it back in words the
 * reader can act on rather than a shrug like "are you sure?".
 *
 * <p>So the dialog names the three things a reader needs to know BEFORE agreeing, and that no "are you
 * sure?" ever contains: WHO it will run as, WHICH server it will reach, and HOW MANY real statements it
 * will send. The caller matters most. The first write census ever run measured the guest that happened
 * to be current while the operator believed they were measuring the back office, and spent 22 refused
 * statements saying nothing about anything.
 *
 * <h3>And the refusals come first</h3>
 *
 * <p>A run that cannot be allowed is not a dialog to be dismissed: the button should never offer it.
 * {@link #refusal} is why this run must not be offered — a missing session, a server this tool may not
 * write to — and the window disables Run and shows that sentence instead. Production is refused by
 * {@link WriteSweep#hostRefusal}, which is the same guard the command line uses, deliberately: a second
 * copy of that rule here is a second place for it to be wrong.
 *
 * @author Claude Code
 */
final class WriteRunConfirmation {

    private WriteRunConfirmation() {
    }

    /**
     * Why this run must not be offered, or null when it may be.
     *
     * @param slot the caller the panel is set to, or null when none is chosen
     * @param username who that slot is signed in as, or null when it holds no session
     * @param server what the window would connect to, as the user sees it
     */
    static String refusal(String slot, String username, String server) {
        if (slot == null || slot.isBlank())
            return "Choose the caller to run as. A write census is true of ONE caller, and the window"
                 + " will not fall back to whichever session is current.";
        if (username == null || username.isBlank())
            return "The '" + slot + "' slot holds no session. Sign in as that caller first — what a"
                 + " write run reports is true of who it ran as, and nothing else.";
        if (server == null || server.isBlank())
            return "Name a server above.";
        // The command line's own guard, called rather than copied.
        String host = WriteSweep.hostRefusal(server);
        if (host != null)
            return host;
        return null;
    }

    /**
     * What the window asks before it sends anything, or null when the run must not be offered.
     *
     * @param statements how many real statements the run will send, counting the companions
     */
    static String question(String slot, String username, String server, String what, int statements) {
        if (refusal(slot, username, server) != null)
            return null;
        return "Send " + statements + " real statement" + (statements == 1 ? "" : "s")
             + " to " + server + "?\n\n"
             + "Running: " + what + "\n"
             + "As: " + username + "  (the '" + slot + "' slot)\n\n"
             + "Each statement executes and is then rolled back by a companion that cannot succeed, so"
             + " nothing should be left behind — and every refusal is written to the server's own log,"
             + " where it sits beside the real ones somebody else is watching for.";
    }

    /** The button's label, which says what will happen rather than what the panel is called. */
    static String runLabel(String what) {
        return "Run " + what + "…";
    }
}
