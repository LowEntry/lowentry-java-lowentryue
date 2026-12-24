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

1. Change the version in `pom.xml` and in this file.
2. Write what is new in `RELEASE_NOTES.md`.
3. Push it, and run the "Release" workflow on GitHub (Actions, Release, Run workflow).

The workflow runs the tests, publishes to Maven, and makes a release on GitHub with the jar and the notes. The page on public.lowentry.com shows the releases of this repository, so it's always the same. A version on Maven can never be changed or removed.

The secrets of the workflow: `CENTRAL_USERNAME` and `CENTRAL_PASSWORD` are a user token of https://central.sonatype.com (they expire, make a new one then), `GPG_PRIVATE_KEY` is a key without a password that was sent to `keyserver.ubuntu.com`.
