package org.kadampabookings.kbs.cli.config;

/**
 * The data source every front end of this tool asks.
 *
 * <h3>Why it is here rather than in either front end</h3>
 *
 * <p>The terminal had it as a constant of its own, which was right while the terminal was the only thing
 * that asked anything. A second front end needs the same value, and a constant copied into two modules is
 * two things that must agree with nothing making them — the fault this tool spent a day removing from its
 * own argument handling. So it lives in the shared, platform-independent module both executables sit on.
 *
 * <p><b>Its own package, deliberately.</b> {@code org.kadampabookings.kbs.cli} already belongs to the
 * terminal executable, and a second module declaring the same package would be a JPMS split package —
 * which this repository's notes record as the fault that stops every executable launching.
 *
 * @author Claude Code
 */
public final class KbsDataSource {

    /**
     * Modality's data source id, as the server knows it.
     *
     * <p>Not a connection string and not a choice: it names which data source a query argument is for, and
     * the server has one. It is here so that a front end cannot ask a different one by accident.
     */
    public static final String ID = "MDS";

    private KbsDataSource() {
    }
}
