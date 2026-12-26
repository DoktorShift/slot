#!/bin/sh
# Puts slot, its Java runtime and a starter together for one system: app.sh windows|linux VERSION. Called by build.sh.
# It is the same layout that Java's own packaging tool makes. That one only works for the system it runs on.
set -e
for=$1; version=$2
case $for in windows|linux) ;; *) echo "windows or linux?" >&2; exit 1;; esac
export LC_ALL=C PATH="$JAVA_HOME/bin:$PATH"
all=${ALL:-build/installers}
dl=build/installers/dl; parts=desktopApp/build/parts/$for; out=$all/$for/slot
rm -rf "$all/$for"; mkdir -p "$out" $all/$for/jdk
if [ "$for" = windows ]; then unzip -q "$dl"/OpenJDK21U-jdk_x64_windows_*.zip -d $all/$for/jdk; app=$out/app; run=$out/runtime; native="skiko-windows-x64.dll skiko-windows-x64.dll.sha256 icudtl.dat"; more=,jdk.accessibility,jdk.crypto.mscapi
else tar -xzf "$dl"/OpenJDK21U-jdk_x64_linux_*.tar.gz -C $all/$for/jdk; app=$out/lib/app; run=$out/lib/runtime; native="libskiko-linux-x64.so libskiko-linux-x64.so.sha256"; more=,jdk.security.auth; fi
jdk=$(ls -d "$all/$for"/jdk/*)
mkdir -p "$app/resources"
jlink --module-path "$jdk/jmods" --output "$run" --strip-java-debug-attributes --no-header-files --no-man-pages --compress zip-6 \
  --add-modules java.desktop,java.logging,java.management,java.naming,java.net.http,java.sql,java.xml,jdk.crypto.ec,jdk.httpserver,jdk.unsupported$more
# Only the graphics library for this system goes in, and lies open, so that slot never has to unpack it.
cp "$parts"/*.jar "$app/"; rm "$app"/skiko-awt-runtime-all-*.jar
unzip -qo "$parts"/skiko-awt-runtime-all-*.jar $native -d "$app"
{
  printf '[Application]\n'
  for j in desktopApp.jar $(cd "$app" && ls *.jar | grep -v '^desktopApp.jar$'); do if [ "$for" = windows ]; then printf 'app.classpath=$APPDIR\\%s\n' "$j"; else printf 'app.classpath=$APPDIR/%s\n' "$j"; fi; done
  printf 'app.mainclass=dev.slot.desktop.MainKt\n\n[JavaOptions]\n'
  for o in "-Djpackage.app-version=$version" '-Dcompose.application.resources.dir=$APPDIR/resources' -Dcompose.application.configure.swing.globals=true -Xmx1200m "-Dslot.version=$version" \
    --add-opens=java.desktop/sun.awt=ALL-UNNAMED -Dslf4j.internal.verbosity=ERROR '-Dskiko.library.path=$APPDIR'; do printf 'java-options=%s\n' "$o"; done
} > "$app/slot.cfg"
# The starter is part of the JDK for that system.
mkdir -p $all/$for/x; (cd $all/$for/x && jmod extract "../jdk/$(basename "$jdk")/jmods/jdk.jpackage.jmod")
res=$all/$for/x/classes/jdk/jpackage/internal/resources
if [ "$for" = windows ]; then
  npx --yes resedit-cli@2.0.0 --in "$res/jpackageapplauncherw.exe" --out "$out/slot.exe" --icon 1,desktopApp/icons/Slot.ico --file-version "$version.0" --product-version "$version.0" \
    --product-name slot --file-description slot --company-name slot --original-filename slot.exe --internal-name slot --legal-copyright "© 2026 slot"
  perl -pi -e 's/\n/\r\n/' "$app/slot.cfg"
else
  mkdir -p "$out/bin"; cp "$res/jpackageapplauncher" "$out/bin/slot"; cp "$res/libjpackageapplauncheraux.so" "$out/lib/libapplauncher.so"; chmod 755 "$out/bin/slot"
  cp desktopApp/icons/slot.png "$out/lib/slot.png"
fi
cp LICENSE "$out/$([ "$for" = windows ] && echo LICENSE.txt || echo lib/LICENSE)"
rm -rf $all/$for/x $all/$for/jdk
du -sh "$out"
