# R8 rules for build.sh. Components named in the manifest are kept by the rules aapt2 generates.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable
# Compile-time only annotations emitted by kotlinc.
-dontwarn org.jetbrains.annotations.**
