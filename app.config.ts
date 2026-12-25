import type { ExpoConfig } from "expo/config";

const config: ExpoConfig = {
  name: "素材测试",
  slug: "material-tester",
  version: "1.0.0",
  orientation: "portrait",
  icon: "./assets/images/icon.png",
  scheme: "materialtester",
  userInterfaceStyle: "light",
  extra: process.env.EAS_PROJECT_ID ? { eas: { projectId: process.env.EAS_PROJECT_ID } } : {},
  android: {
    package: "com.materialtester.app",
    versionCode: 1,
    permissions: ["POST_NOTIFICATIONS", "MANAGE_EXTERNAL_STORAGE"],
    adaptiveIcon: {
      foregroundImage: "./assets/images/android-icon-foreground.png",
      backgroundColor: "#07111F",
      monochromeImage: "./assets/images/android-icon-monochrome.png"
    },
    predictiveBackGestureEnabled: false
  },
  plugins: [
    "expo-router",
    "expo-asset",
    ["expo-video", { supportsBackgroundPlayback: false, supportsPictureInPicture: false }],
    ["expo-splash-screen", {
      image: "./assets/images/splash-icon.png",
      imageWidth: 200,
      resizeMode: "contain",
      backgroundColor: "#07111F"
    }],
    ["expo-build-properties", {
      android: { buildArchs: ["armeabi-v7a", "arm64-v8a"], minSdkVersion: 24 }
    }]
  ],
  experiments: { typedRoutes: true, reactCompiler: true }
};
export default config;
