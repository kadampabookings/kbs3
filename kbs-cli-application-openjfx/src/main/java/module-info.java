// File managed by WebFX (DO NOT EDIT MANUALLY)

/**
 * The OpenJFX executable module of the KBS command-line client: the same tool with a window.
 */
module kbs.cli.application.openjfx {

    // Direct dependencies modules
    requires kbs.cli.application;
    requires modality.base.shared.domainmodel;
    requires webfx.kit.javafxgraphics.openjfx;
    requires webfx.kit.platform.visibility.openjfx;
    requires webfx.platform.boot.java;
    requires webfx.platform.os.jre;
    requires webfx.stack.db.submit.buscall;
    requires webfx.stack.db.submit.remote;
    requires webfx.stack.orm.dql.query.interceptor;
    requires webfx.stack.orm.dql.submit.interceptor;

    // Resources packages
    opens dev.webfx.platform.conf.exe;
    opens dev.webfx.platform.meta.exe;

}