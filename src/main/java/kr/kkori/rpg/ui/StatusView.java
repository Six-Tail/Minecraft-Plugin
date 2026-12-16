package kr.kkori.rpg.ui;

import org.bukkit.entity.Player;

/** 레벨과 소지금을 항상 보여 주는 화면. 리소스팩이 있으면 {@link Hud}, 없으면 {@link Sidebar}를 쓴다. */
public interface StatusView {

    void show(Player player);

    /** 표시할 내용이 바뀌었을 때 호출한다. */
    void refresh(Player player);

    void remove(Player player);

    /** 시네마틱처럼 화면을 비워야 할 때 잠시 가린다. */
    default void setVisible(Player player, boolean visible) {
    }
}
