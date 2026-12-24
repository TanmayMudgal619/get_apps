import 'dart:typed_data';

/// [AppMetaInfo] is the model for app metadata without icon bytes.
class AppMetaInfo {
  String appName;
  String appPackage;
  String? description;
  bool isLaunchable;
  bool isSystemApp;
  int versionCode;
  String? versionName;

  AppMetaInfo({
    required this.appName,
    required this.appPackage,
    required this.description,
    required this.isLaunchable,
    required this.isSystemApp,
    required this.versionCode,
    required this.versionName,
  });

  factory AppMetaInfo.fromAndroidData(dynamic appData) {
    return AppMetaInfo(
      appName: appData["appName"],
      appPackage: appData["packageName"],
      description: appData["description"],
      isLaunchable: appData["isLaunchable"],
      isSystemApp: appData["isSystemApp"],
      versionCode: appData["versionCode"],
      versionName: appData["versionName"],
    );
  }
}

/// [AppInfo] is the model for app data, extending [AppMetaInfo] with icon bytes.
class AppInfo extends AppMetaInfo {
  Uint8List appIcon;

  AppInfo({
    required super.appName,
    required super.appPackage,
    required this.appIcon,
    required super.description,
    required super.isLaunchable,
    required super.isSystemApp,
    required super.versionCode,
    required super.versionName,
  });

  factory AppInfo.fromAndroidData(dynamic appData) {
    return AppInfo(
      appName: appData["appName"],
      appPackage: appData["packageName"],
      appIcon: Uint8List.fromList(appData["icon"]),
      description: appData["description"],
      isLaunchable: appData["isLaunchable"],
      isSystemApp: appData["isSystemApp"],
      versionCode: appData["versionCode"],
      versionName: appData["versionName"],
    );
  }
}

/// [ActionNotification] is the model for notifications received from android
/// for add/remove of package.
class ActionNotification {
  String packageName;
  String action;

  ActionNotification({required this.packageName, required this.action});

  factory ActionNotification.fromMap(Map<dynamic, dynamic> actionNotification) {
    return ActionNotification(
      packageName: actionNotification["packageName"]!,
      action: actionNotification["action"]!,
    );
  }
}


enum AppType{
  all, system, user
}

enum LaunchType{
  all, launchable, nonLaunchable
}
