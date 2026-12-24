package lowentry.ue.libs.jackson.dataformat.javaprop;


import lowentry.ue.libs.jackson.core.Version;
import lowentry.ue.libs.jackson.core.Versioned;
import lowentry.ue.libs.jackson.core.util.VersionUtil;


/**
 * Automatically generated from PackageVersion.java.in during
 * packageVersion-generate execution of maven-replacer-plugin in
 * pom.xml.
 */
@SuppressWarnings("all")
public final class PackageVersion implements Versioned
{
	public final static Version VERSION = VersionUtil.parseVersion("2.10.2", "lowentry.ue.libs.jackson.dataformat", "jackson-dataformat-properties");
	
	@Override
	public Version version()
	{
		return VERSION;
	}
}
