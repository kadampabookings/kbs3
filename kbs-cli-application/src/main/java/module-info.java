// File managed by WebFX (DO NOT EDIT MANUALLY)

/**
 * The KBS command-line client application (cross-platform non-executable module): the probe catalogue, the invariants and the rehearsal matrix.
 */
module kbs.cli.application {

    // Direct dependencies modules
    requires modality.base.shared.domainmodel;
    requires webfx.extras.type;
    requires webfx.platform.async;
    requires webfx.stack.com.bus.call;
    requires webfx.stack.db.query.cli;
    requires webfx.stack.db.querypush;
    requires webfx.stack.db.querypush.buscall;
    requires webfx.stack.orm.domainmodel;

    // Exported packages
    exports org.kadampabookings.kbs.cli.analyze;
    exports org.kadampabookings.kbs.cli.config;
    exports org.kadampabookings.kbs.cli.readscope;
    exports org.kadampabookings.kbs.cli.writescope;

}