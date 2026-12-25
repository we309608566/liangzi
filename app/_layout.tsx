import { Stack } from "expo-router";
import { StatusBar } from "expo-status-bar";
import { useEffect } from "react";
import * as NavigationBar from "expo-navigation-bar";

export default function RootLayout() {
  useEffect(() => { void NavigationBar.setVisibilityAsync("visible").catch(() => undefined); }, []);
  return <><StatusBar style="dark" /><Stack screenOptions={{ headerShown: false }} /></>;
}