package dev.betteronenote.extension;

@SuppressWarnings("unused")
public final class MsalSignatureSpoof {
    private static final String ONENOTE_PACKAGE = "com.microsoft.office.onenote";
    private static final String STOCK_SHA1 = "fcg80qvoM1YMKJZibjBwQcDfOno=";
    private static final String STOCK_SHA512 =
        "iPULpH0pq8ms1Qy7cOzGsVRQN7/zW4IbW+UKcajvtrTrzM5o5VcaghNEA1Ho4Wq7ay0efqqJcalxa8eHxVnHKA==";

    private MsalSignatureSpoof() {}

    public static String sha1ForPackage(String packageName) {
        return ONENOTE_PACKAGE.equals(packageName) ? STOCK_SHA1 : null;
    }

    public static String sha512ForPackage(String packageName) {
        return ONENOTE_PACKAGE.equals(packageName) ? STOCK_SHA512 : null;
    }
}
