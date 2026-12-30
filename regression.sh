#!/bin/bash
set -eu
mkdir -p tests
javac -d tests src/{QuickJoin,ImportHistory,CardAudit,CardOriginal,Burst,Original,Delivery,UltraJpeg,MpfPreview,GpsExif,EarlyFix,CardPass,ShotQueue,Camera,Cadence,Trial,Jpeg,Signals,Recovery,Legacy,CameraNetwork}.java RollingTest.java WifiJoinTest.java HdrTest.java PreviewTest.java test-only/PreviewFixture.java ImportHistoryTest.java test-only/TransferMenu.java TransferMenuTest.java OriginalRecoveryTest.java BurstTest.java CaptureTest.java ShotTest.java Test.java DiagnosticsTest.java LegacyTest.java NetworkTest.java CadenceTest.java
for t in RollingTest WifiJoinTest HdrTest PreviewTest ImportHistoryTest TransferMenuTest OriginalRecoveryTest BurstTest CaptureTest ShotTest CadenceTest LegacyTest DiagnosticsTest NetworkTest Test; do java -Djava.awt.headless=true -cp tests dev.stillport.$t; done
