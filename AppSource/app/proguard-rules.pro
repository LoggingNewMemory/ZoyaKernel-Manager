# ZoyaKernel Manager R8 / ProGuard rules

# Preserve JNI class names and native methods resolved by C symbol name
-keep class kana.wesley.yamada.zoyakernel.manager.ZoyaKernelIoctl {
    native <methods>;
}
-keep class kana.wesley.yamada.zoyakernel.manager.ZoyaKernelBootEditor {
    native <methods>;
}

# Preserve BootEditorCallback and its onLog(String) method called via JNI GetMethodID
-keep interface kana.wesley.yamada.zoyakernel.manager.BootEditorCallback {
    void onLog(java.lang.String);
}
-keep class * implements kana.wesley.yamada.zoyakernel.manager.BootEditorCallback {
    void onLog(java.lang.String);
}
