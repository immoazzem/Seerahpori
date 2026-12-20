# SDK request logs can include short-lived playback authorization. Remove these calls.
-maximumremovedandroidloglevel 6
# Keep the names and model fields used by the SDK codecs.
-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod
-keep,allowoptimization class net.bunny.** { *; }
-keep,allowoptimization class org.openapitools.client.** { *; }
-keep,allowoptimization class dev.mh.seerahpori.** { *; }
