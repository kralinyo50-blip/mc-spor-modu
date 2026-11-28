package com.mcsport.network.network_packet;

import com.mcsport.advancement.ModCriteriaTriggers;
import com.mcsport.match.BallType;
import com.mcsport.match.MatchManager;
import com.mcsport.match.Team;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client asks the server to put the sender into a team (or spectator slot)
 * and optionally mark them as that team's goalkeeper.
 */
public class JoinTeamC2S {

    private final Team team;
    private final boolean keeper;

    public JoinTeamC2S(Team team, boolean keeper) {
        this.team = team;
        this.keeper = keeper;
    }

    public JoinTeamC2S(FriendlyByteBuf buffer) {
        this.team = Team.byOrdinal(buffer.readByte());
        this.keeper = buffer.readBoolean();
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeByte(team.ordinal());
        buffer.writeBoolean(keeper);
    }

    public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            MatchManager manager = MatchManager.get((ServerLevel) player.level());
            manager.setTeam(player.getUUID(), team);
            // Volleyball has no goalkeeper, so the keeper flag is refused
            // server-side even if a modified client asks for it.
            boolean wantsKeeper = keeper && team != Team.SPECTATOR
                    && manager.getSettings().getSport() != BallType.VOLLEYBALL;
            manager.setKeeper(player.getUUID(), wantsKeeper);
            if (team != Team.SPECTATOR) {
                ModCriteriaTriggers.TEAM_JOIN.trigger(player, 1);
            }
            manager.broadcast(player.server);
        });
        context.setPacketHandled(true);
    }
}
