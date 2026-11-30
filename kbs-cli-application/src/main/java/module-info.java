// File managed by WebFX (DO NOT EDIT MANUALLY)

/**
 * The KBS command-line client application (cross-platform non-executable module): the probe catalogue, the invariants and the rehearsal matrix.
 */
module kbs.cli.application {

    // Direct dependencies modules
    requires webfx.stack.db.query.cli;

    // Exported packages
    exports org.kadampabookings.kbs.cli.config;
    exports org.kadampabookings.kbs.cli.readscope;

}