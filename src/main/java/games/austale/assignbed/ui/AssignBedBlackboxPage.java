package games.austale.assignbed.ui;

import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.codec.codecs.simple.StringCodec;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime;
import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.pages.InteractiveCustomUIPage;
import com.hypixel.hytale.server.core.ui.builder.EventData;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import games.austale.assignbed.service.BedAssignService;

import javax.annotation.Nonnull;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AssignBedBlackboxPage extends InteractiveCustomUIPage<AssignBedBlackboxPage.AssignBedEventData> {

    private static final String UI_BLACKBOX_PAGE = "Pages/AssignBedBlackbox.ui";
    private static final String KEY_ACTION = "Action";
    private static final String KEY_TARGET_NAME = "@TargetName";
    private static final String ACTION_ASSIGN_SELF = "AssignSelf";
    private static final String ACTION_CANCEL = "Cancel";
    private static final Pattern ACTION_PATTERN = Pattern.compile("\"Action\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern TARGET_NAME_PATTERN = Pattern.compile("\"@TargetName\"\\s*:\\s*\"([^\"]*)\"");

    @Nonnull
    private static final BuilderCodec<AssignBedEventData> EVENT_CODEC;

    static {
        BuilderCodec.Builder<AssignBedEventData> builder = BuilderCodec
                .builder(AssignBedEventData.class, AssignBedEventData::new);
        builder.append(new KeyedCodec<>(KEY_ACTION, new StringCodec()), AssignBedEventData::setAction,
                AssignBedEventData::getAction);
        builder.append(new KeyedCodec<>(KEY_TARGET_NAME, new StringCodec()), AssignBedEventData::setTargetName,
                AssignBedEventData::getTargetName);
        EVENT_CODEC = builder.build();
    }

    private final BedAssignService assignService;

    public AssignBedBlackboxPage(@Nonnull PlayerRef playerRef, @Nonnull BedAssignService assignService) {
        super(playerRef, CustomPageLifetime.CanDismiss, EVENT_CODEC);
        this.assignService = assignService;
    }

    @Override
    public void build(@Nonnull Ref<EntityStore> ref, @Nonnull UICommandBuilder commandBuilder,
                      @Nonnull UIEventBuilder eventBuilder, @Nonnull Store<EntityStore> store) {
        commandBuilder.append(UI_BLACKBOX_PAGE);
        commandBuilder.set("#TargetInput.Value", "");
        commandBuilder.set("#Error.Visible", false);
        commandBuilder.set("#Error.Text", "");

        eventBuilder.addEventBinding(
                CustomUIEventBindingType.Activating,
                "#AssignButton",
                EventData.of(KEY_TARGET_NAME, "#TargetInput.Value"),
                false
        );
        eventBuilder.addEventBinding(
                CustomUIEventBindingType.Activating,
                "#AssignSelfButton",
                EventData.of(KEY_ACTION, ACTION_ASSIGN_SELF),
                false
        );
        eventBuilder.addEventBinding(
                CustomUIEventBindingType.Activating,
                "#CancelButton",
                EventData.of(KEY_ACTION, ACTION_CANCEL),
                false
        );
    }

    @Override
    public void handleDataEvent(@Nonnull Ref<EntityStore> ref, @Nonnull Store<EntityStore> store,
                                @Nonnull String data) {
        String action = extractJsonString(data, ACTION_PATTERN);
        String targetName = extractJsonString(data, TARGET_NAME_PATTERN);
        if (action == null && targetName == null) {
            return;
        }
        AssignBedEventData parsed = new AssignBedEventData();
        parsed.setAction(action);
        parsed.setTargetName(targetName);
        handleDataEvent(ref, store, parsed);
    }

    @Override
    public void handleDataEvent(@Nonnull Ref<EntityStore> ref, @Nonnull Store<EntityStore> store,
                                @Nonnull AssignBedEventData data) {
        if (data == null) {
            return;
        }

        Player player = store.getComponent(ref, Player.getComponentType());
        if (player == null) {
            close();
            return;
        }
        if (assignService == null) {
            displayError("Bed assign service unavailable.");
            return;
        }

        String targetName = data.getTargetName();
        if (targetName != null) {
            if (targetName.isBlank()) {
                displayError("Enter a player name.");
                return;
            }
            close();
            assignService.offerBinding(player, targetName.trim());
            return;
        }

        String action = data.getAction();
        if (action == null) {
            return;
        }
        if (ACTION_CANCEL.equalsIgnoreCase(action)) {
            close();
            return;
        }
        if (ACTION_ASSIGN_SELF.equalsIgnoreCase(action)) {
            close();
            assignService.assignSelf(player);
            return;
        }
    }

    private void displayError(String message) {
        UICommandBuilder builder = new UICommandBuilder();
        builder.set("#Error.Visible", true);
        builder.set("#Error.Text", message == null ? "" : message);
        sendUpdate(builder);
    }

    private static String extractJsonString(String data, Pattern pattern) {
        if (data == null) {
            return null;
        }
        Matcher matcher = pattern.matcher(data);
        if (!matcher.find()) {
            return null;
        }
        return matcher.group(1);
    }

    public static final class AssignBedEventData {
        private String action;
        private String targetName;

        public String getAction() {
            return action;
        }

        public String getTargetName() {
            return targetName;
        }

        private void setAction(String action) {
            this.action = action;
        }

        private void setTargetName(String targetName) {
            this.targetName = targetName;
        }
    }
}
