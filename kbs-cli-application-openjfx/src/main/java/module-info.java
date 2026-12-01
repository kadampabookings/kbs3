// File managed by WebFX (DO NOT EDIT MANUALLY)

/**
 * The OpenJFX executable module of the KBS command-line client: the same tool with a window.
 */
module kbs.cli.application.openjfx {

    // Direct dependencies modules
    requires javafx.base;
    requires javafx.controls;
    requires javafx.graphics;
    requires kbs.cli.application;
    requires modality.base.client.entities;
    requires modality.base.client.i18n;
    requires modality.base.client.time;
    requires modality.base.shared.domainmodel;
    requires modality.base.shared.entities;
    requires modality.crm.shared.authn;
    requires webfx.kit.javafxgraphics.openjfx;
    requires webfx.kit.platform.visibility.openjfx;
    requires webfx.platform.blob.jre;
    requires webfx.platform.boot.java;
    requires webfx.platform.fetch.jre;
    requires webfx.platform.os.jre;
    requires webfx.platform.substitution.var;
    requires webfx.platform.windowhistory.jre;
    requires webfx.platform.windowlocation.jre;
    requires webfx.stack.com.bus.call;
    requires webfx.stack.db.query.cli;
    requires webfx.stack.db.querypush;
    requires webfx.stack.db.querypush.buscall;
    requires webfx.stack.db.querypush.client.simple;
    requires webfx.stack.db.submit.buscall;
    requires webfx.stack.db.submit.remote;
    requires webfx.stack.orm.domainmodel;
    requires webfx.stack.orm.dql.query.interceptor;
    requires webfx.stack.orm.dql.querypush.interceptor;
    requires webfx.stack.orm.dql.submit.interceptor;
    requires webfx.stack.push.client.simple;

    // Exported packages
    exports org.kadampabookings.kbs.cli.ui;

    // Resources packages
    opens dev.webfx.extras.i18n.exe;
    opens dev.webfx.platform.conf.exe;
    opens dev.webfx.platform.meta.exe;

    // Provided services
    provides dev.webfx.platform.substitution.var.spi.VariablesResolver with org.kadampabookings.kbs.cli.ui.KbsCliUiVariablesResolver;
    provides javafx.application.Application with org.kadampabookings.kbs.cli.ui.KbsCliUiApplication;

}