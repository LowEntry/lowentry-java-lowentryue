# LowEntryUE

A Java library for the [Low Entry Unreal Engine plugins](https://public.lowentry.com/files/LowEntryUE/java/). It has the server for the Socket Connection plugin, and the same encryption, compression, hashing and byte data functions as the plugins. Needs Java 11 or higher.

```xml
<dependency>
	<groupId>com.lowentry</groupId>
	<artifactId>lowentryue</artifactId>
	<version>4.0.0</version>
</dependency>
```

Examples are in `src/main/java/lowentry/ue/examples`.

## Coming from LowEntryUE4

This library was called `lowentryue4` up to version 3.0.1. Change the dependency, and replace `lowentry.ue4` with `lowentry.ue` in your code. Encrypted data, byte data and socket connections stay compatible.

## Testing

`mvn test` (needs Java 17 or higher)

## Releasing

Everything goes through https://central.sonatype.com, the old `oss.sonatype.org` was shut down in June 2025.

1. Once per computer: a user token of central.sonatype.com in `~/.m2/settings.xml` as the server `central`, and a GPG key that was sent to `keyserver.ubuntu.com`.
2. Change the version in `pom.xml` and in this file.
3. `mvn clean deploy -Prelease`
4. Check it on https://central.sonatype.com/publishing/deployments and click on Publish. A version can never be changed or removed after that.
5. Add the jar and the release notes to the page (repository `lowentry-www-public`).
