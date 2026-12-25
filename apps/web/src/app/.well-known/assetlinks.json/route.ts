/**
 * Lets the Android app open the site's links itself (App Links): Android asks for this file when the app is
 * installed. The fingerprint is the one key that signs the app on Google Play and the APK on GitHub.
 */
export const GET = () =>
  Response.json([
    {
      relation: ["delegate_permission/common.handle_all_urls"],
      target: {
        namespace: "android_app",
        package_name: "com.haithamassoli.aywabayan",
        sha256_cert_fingerprints: [
          "2F:4D:21:5F:8B:74:88:25:E6:60:AA:A9:56:01:22:6B:C8:8E:CA:DE:B8:06:F8:5B:DC:5C:65:80:E4:46:29:3D",
        ],
      },
    },
  ]);
