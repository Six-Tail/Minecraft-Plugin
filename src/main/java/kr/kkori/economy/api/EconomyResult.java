package kr.kkori.economy.api;

/** 잔고 변경 결과. SUCCESS가 아니면 잔고는 전혀 바뀌지 않는다. */
public enum EconomyResult {
    SUCCESS,
    /** 금액이 1 미만 */
    INVALID_AMOUNT,
    INSUFFICIENT_FUNDS,
    MAX_BALANCE_EXCEEDED,
    /** 보내는 계좌와 받는 계좌가 같음 */
    SAME_ACCOUNT;

    public boolean isSuccess() {
        return this == SUCCESS;
    }
}
