package com.zari.common.crypto;

/** 화면과 로그에 민감 정보를 일부만 보여주기 위한 유틸. 값이 없으면(null, 빈 문자열) 그대로 돌려준다. */
public final class MaskingUtils {

    private static final String MASK = "*";
    private static final int ACCOUNT_VISIBLE = 3;

    private MaskingUtils() {}

    /** 계좌번호의 앞 3자리와 뒤 3자리만 남긴다. 6자리 이하는 전부 드러나므로 모두 가린다. */
    public static String maskAccount(String account) {
        if (account == null) {
            return null;
        }
        int length = account.length();
        if (length <= ACCOUNT_VISIBLE * 2) {
            return MASK.repeat(length);
        }
        return account.substring(0, ACCOUNT_VISIBLE)
                + MASK.repeat(length - ACCOUNT_VISIBLE * 2)
                + account.substring(length - ACCOUNT_VISIBLE);
    }

    /** 이름의 첫 글자와 끝 글자만 남긴다. 두 글자는 첫 글자만 남기고, 한 글자는 가린다. */
    public static String maskName(String name) {
        if (name == null) {
            return null;
        }
        int length = name.length();
        if (length <= 1) {
            return MASK.repeat(length);
        }
        if (length == 2) {
            return name.charAt(0) + MASK;
        }
        return name.charAt(0) + MASK.repeat(length - 2) + name.charAt(length - 1);
    }
}
