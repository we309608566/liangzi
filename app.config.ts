import type { ExpoConfig } from "expo/config";

const config: ExpoConfig = {
  name: "素材测试",
  slug: "material-tester",
  version: "0.1.0",
  orientation: "portrait",
  scheme: "materialtester",
  userInterfaceStyle: "light",
  android: {
    package: "com.we309608566.materialtester",
    versionCode: 1,
    permissions: ["MANAGE_EXTERNAL_STORAGE", "READ_MEDIA_IMAGES", "READ_MEDIA_VIDEO", "POST_NOTIFICATIONS"]
  },
  plugins: ["expo-router", "expo-screen-orientation", "expo-file-system", "expo-video"],
  experiments: { typedRoutes: true }
};
export default config;
