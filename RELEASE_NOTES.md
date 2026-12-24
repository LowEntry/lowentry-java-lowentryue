Renamed the library from LowEntryUE4 to LowEntryUE: it's now com.lowentry:lowentryue in Maven, replace lowentry.ue4 with lowentry.ue in your code. Everything stays compatible with the plugins and with existing data.

Fixed several bugs with websockets in the SimpleSocketServer: messages that arrived together got lost, messages in multiple parts were put together wrong, and pings were never answered. Fixed a crash when encrypting empty data with a hash. Fixed getDateStringIso, reverseBitsCombined and increaseNumericStringByOne. Added automated tests.
