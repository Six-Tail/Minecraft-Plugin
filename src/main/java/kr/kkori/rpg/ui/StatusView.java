package kr.kkori.rpg.ui;

import org.bukkit.entity.Player;

/** 레벨과 소지금을 항상 보여 주는 화면. 리소스팩이 있으면 {@link Hud}, 없으면 {@link Sidebar}를 쓴다. */
public interface StatusView {

    void show(Player player);

    /** 표시할 내용이 바뀌었을 때 호출한다. */
    void refresh(Player player);

    void remove(Player player);
}
