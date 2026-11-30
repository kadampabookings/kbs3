// File managed by WebFX (DO NOT EDIT MANUALLY)

/**
 * The window of the KBS command-line client (cross-platform non-executable module): the UI half, kept away from the terminal.
 */
module kbs.cli.ui {

    // Direct dependencies modules
    requires javafx.base;
    requires javafx.controls;
    requires javafx.graphics;
    requires kbs.cli.application;
    requires webfx.stack.db.query.cli;

    // Exported packages
    exports org.kadampabookings.kbs.cli.ui;

    // Provided services
    provides javafx.application.Application with org.kadampabookings.kbs.cli.ui.KbsCliUiApplication;

}