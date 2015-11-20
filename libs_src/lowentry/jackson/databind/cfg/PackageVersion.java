package lowentry.jackson.databind.cfg;

import lowentry.jackson.core.Version;
import lowentry.jackson.core.Versioned;
import lowentry.jackson.core.util.VersionUtil;

/**
 * Automatically generated from PackageVersion.java.in during
 * packageVersion-generate execution of maven-replacer-plugin in
 * pom.xml.
 */
public final class PackageVersion implements Versioned {
    public final static Version VERSION = VersionUtil.parseVersion(
        "2.5.3", "lowentry.jackson.core", "jackson-databind");

    @Override
    public Version version() {
        return VERSION;
    }
}
