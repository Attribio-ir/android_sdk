# Attribio SDK for Android

This is the [Attribio](https://attribio.ir)™  SDK for Android.

## Web pages opened in the app

The Attribio web SDK tracks pages an app opens, in a Trusted Web Activity or a WebView, but cannot read the device's
advertising ids from a page. Pass them in the url the app opens with `Attribio.appendAdvertisingIds`, e.g. in the
`getLaunchingUrl` of a TWA's `LauncherActivity`:

```java
@Override
protected Uri getLaunchingUrl() {
    Uri.Builder builder = super.getLaunchingUrl().buildUpon();
    Attribio.appendAdvertisingIds(this, builder, 3000 /* timeoutMs */);
    return builder.build();
}
```

It adds the Google advertising ID as the `yektanet_gaid` query param and the OAID as `yektanet_oaid`; the web SDK sends
the Google advertising ID and falls back to the OAID. It is safe to call on the main thread: the ids are read on
background threads and cached, so only the first launch waits, for at most the timeout, and the OAID is only waited for
when there is no Google advertising ID. The OAID needs the `sdk-plugin-oaid` plugin and `AttribioOaid.readOaid`.

A WebView needs no launch url: add the `sdk-plugin-webbridge` plugin, and the web SDK asks it for the ids.

## License

Distributed under the [MIT license](https://opensource.org/licenses/MIT). See [`LICENSE`](LICENSE) for the full text.

[en-helpcenter]: https://attribio.ir
[zh-helpcenter]: https://attribio.ir
[ja-helpcenter]: https://attribio.ir
[ko-helpcenter]: https://attribio.ir
