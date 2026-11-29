package axelotol.modules.impl.combat.kkkshkea.attack;

final class SprintGate {
    enum Action { READY, WAIT, STOP }

    private SprintGate() {}

    static Action decide(boolean localSprint, boolean sentSprint, boolean resetRequired) {
        if (resetRequired && (localSprint || sentSprint)) return Action.STOP;
        return localSprint == sentSprint ? Action.READY : Action.WAIT;
    }
}
