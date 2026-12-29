# Tesseract calls back into Java from the native OCR library.
-keep class com.googlecode.tesseract.android.** { *; }
# Database converters persist enum names.
-keep enum com.smartcard.ai.data.model.** { *; }
