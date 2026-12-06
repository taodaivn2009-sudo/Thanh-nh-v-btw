package com.btwlocator.client;

import net.minecraft.src.GuiButton;
import net.minecraft.src.GuiScreen;
import net.minecraft.src.GuiTextField;
import net.minecraft.src.ResourceLocation;
import net.minecraft.src.StatCollector;
import net.minecraft.src.Tessellator;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import java.util.Collections;
import java.util.List;

/**
 * Pure Minecraft 1.6.4 GuiScreen for managing personal Waypoints.
 *
 * BTW Compatibility Rule:
 * NEVER displays raw (X, Y, Z) coordinates anywhere on this screen so the mod
 * never functions as an F3 coordinate replacement.
 */
public class GuiWaypointManager extends GuiScreen {
    private static final int BTN_ICON_CYCLE = 1;
    private static final int BTN_COLOR_CYCLE = 2;
    private static final int BTN_SAVE_HERE = 3;
    private static final int BTN_PREV_PAGE = 4;
    private static final int BTN_NEXT_PAGE = 5;
    private static final int BTN_DONE = 6;

    private static final int BTN_ROW_TOGGLE_BASE = 100;
    private static final int BTN_ROW_DELETE_BASE = 200;

    private static final int ITEMS_PER_PAGE = 6;
    private static final int PANEL_WIDTH = 310;

    private GuiTextField nameField;
    private WaypointIconType selectedIcon = WaypointIconType.HOUSE;
    private int selectedColorIndex = 1; // Amber default
    private int currentPage = 0;

    private GuiButton iconButton;
    private GuiButton colorButton;
    private GuiButton saveButton;
    private GuiButton prevPageButton;
    private GuiButton nextPageButton;

    private List<Waypoint> dimensionWaypoints = Collections.emptyList();

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        if (this.mc != null && this.mc.theWorld != null) {
            WaypointManager.onWorldChanged(this.mc);
        }

        String preservedText = this.nameField != null ? this.nameField.getText() : null;
        reloadDimensionList();

        int panelLeft = (this.width - PANEL_WIDTH) / 2;
        int fieldX = panelLeft + 10;
        int fieldY = 52;
        int fieldW = PANEL_WIDTH - 20;

        this.nameField = new GuiTextField(this.fontRenderer, fieldX, fieldY, fieldW, 18);
        this.nameField.setMaxStringLength(32);
        this.nameField.setFocused(false);
        if (preservedText != null && !preservedText.isEmpty()) {
            this.nameField.setText(preservedText);
        } else {
            this.nameField.setText(buildDefaultWaypointName());
        }

        rebuildButtons();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void updateScreen() {
        if (this.nameField != null) {
            this.nameField.updateCursorCounter();
        }
    }

    private int getCurrentDimension() {
        return (this.mc != null && this.mc.thePlayer != null) ? this.mc.thePlayer.dimension : 0;
    }

    private void reloadDimensionList() {
        this.dimensionWaypoints = WaypointManager.getWaypointsForDimension(getCurrentDimension());
        int totalPages = getTotalPages();
        if (this.currentPage >= totalPages) {
            this.currentPage = Math.max(0, totalPages - 1);
        }
    }

    private int getTotalPages() {
        if (this.dimensionWaypoints.isEmpty()) {
            return 1;
        }
        return (this.dimensionWaypoints.size() + ITEMS_PER_PAGE - 1) / ITEMS_PER_PAGE;
    }

    private String buildDefaultWaypointName() {
        if (this.dimensionWaypoints.isEmpty()) {
            return StatCollector.translateToLocal("gui.btwlocator.default_home");
        }
        return StatCollector.translateToLocalFormatted("gui.btwlocator.default_point",
                Integer.valueOf(this.dimensionWaypoints.size() + 1));
    }

    @SuppressWarnings("unchecked")
    private void rebuildButtons() {
        this.buttonList.clear();

        int panelLeft = (this.width - PANEL_WIDTH) / 2;
        int controlsY = 76;

        // Icon cycle button (left) + Color cycle button (middle) + Save button (right)
        int iconBtnW = 92;
        int colorBtnW = 92;
        int saveBtnW = PANEL_WIDTH - 20 - iconBtnW - colorBtnW - 8;

        WaypointColors.Preset preset = WaypointColors.getByIndex(this.selectedColorIndex);
        this.iconButton = new GuiButton(
                BTN_ICON_CYCLE,
                panelLeft + 10,
                controlsY,
                iconBtnW,
                20,
                StatCollector.translateToLocalFormatted("gui.btwlocator.icon_label", this.selectedIcon.getDisplayName())
        );
        this.colorButton = new GuiButton(
                BTN_COLOR_CYCLE,
                panelLeft + 10 + iconBtnW + 4,
                controlsY,
                colorBtnW,
                20,
                StatCollector.translateToLocalFormatted("gui.btwlocator.color_label", preset.getDisplayName())
        );
        this.saveButton = new GuiButton(
                BTN_SAVE_HERE,
                panelLeft + 10 + iconBtnW + 4 + colorBtnW + 4,
                controlsY,
                saveBtnW,
                20,
                StatCollector.translateToLocal("gui.btwlocator.save_here")
        );

        this.buttonList.add(this.iconButton);
        this.buttonList.add(this.colorButton);
        this.buttonList.add(this.saveButton);

        // Row action buttons for the current page
        int listTop = 112;
        int rowHeight = 22;
        int startIndex = this.currentPage * ITEMS_PER_PAGE;
        int endIndex = Math.min(this.dimensionWaypoints.size(), startIndex + ITEMS_PER_PAGE);

        for (int i = startIndex; i < endIndex; i++) {
            int rowIdx = i - startIndex;
            int rowY = listTop + rowIdx * rowHeight;
            Waypoint wp = this.dimensionWaypoints.get(i);

            int deleteW = 44;
            int toggleW = 48;
            int deleteX = panelLeft + PANEL_WIDTH - 10 - deleteW;
            int toggleX = deleteX - 4 - toggleW;

            String toggleLabel = StatCollector.translateToLocal(
                    wp.visible ? "gui.btwlocator.hide" : "gui.btwlocator.show"
            );
            this.buttonList.add(new GuiButton(BTN_ROW_TOGGLE_BASE + rowIdx, toggleX, rowY + 1, toggleW, 18, toggleLabel));
            this.buttonList.add(new GuiButton(BTN_ROW_DELETE_BASE + rowIdx, deleteX, rowY + 1, deleteW, 18,
                    StatCollector.translateToLocal("gui.btwlocator.delete")));
        }

        // Pagination & Done footer
        int footerY = Math.min(this.height - 30, listTop + ITEMS_PER_PAGE * rowHeight + 10);
        int totalPages = getTotalPages();

        this.prevPageButton = new GuiButton(
                BTN_PREV_PAGE,
                panelLeft + 10,
                footerY,
                74,
                20,
                StatCollector.translateToLocal("gui.btwlocator.prev_page")
        );
        this.prevPageButton.enabled = this.currentPage > 0;

        this.nextPageButton = new GuiButton(
                BTN_NEXT_PAGE,
                panelLeft + 90,
                footerY,
                74,
                20,
                StatCollector.translateToLocal("gui.btwlocator.next_page")
        );
        this.nextPageButton.enabled = this.currentPage < totalPages - 1;

        GuiButton doneButton = new GuiButton(
                BTN_DONE,
                panelLeft + PANEL_WIDTH - 78,
                footerY,
                68,
                20,
                StatCollector.translateToLocal("gui.btwlocator.done")
        );

        this.buttonList.add(this.prevPageButton);
        this.buttonList.add(this.nextPageButton);
        this.buttonList.add(doneButton);
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button == null || !button.enabled) {
            return;
        }
        int id = button.id;
        if (id == BTN_ICON_CYCLE) {
            this.selectedIcon = this.selectedIcon.next();
            rebuildButtons();
        } else if (id == BTN_COLOR_CYCLE) {
            this.selectedColorIndex = (this.selectedColorIndex + 1) % WaypointColors.PRESETS.length;
            rebuildButtons();
        } else if (id == BTN_SAVE_HERE) {
            saveCurrentLocation();
        } else if (id == BTN_PREV_PAGE) {
            if (this.currentPage > 0) {
                this.currentPage--;
                rebuildButtons();
            }
        } else if (id == BTN_NEXT_PAGE) {
            if (this.currentPage < getTotalPages() - 1) {
                this.currentPage++;
                rebuildButtons();
            }
        } else if (id == BTN_DONE) {
            this.mc.displayGuiScreen(null);
        } else if (id >= BTN_ROW_TOGGLE_BASE && id < BTN_ROW_TOGGLE_BASE + ITEMS_PER_PAGE) {
            int idx = this.currentPage * ITEMS_PER_PAGE + (id - BTN_ROW_TOGGLE_BASE);
            if (idx >= 0 && idx < this.dimensionWaypoints.size()) {
                WaypointManager.toggleVisibility(this.dimensionWaypoints.get(idx).id);
                reloadDimensionList();
                rebuildButtons();
            }
        } else if (id >= BTN_ROW_DELETE_BASE && id < BTN_ROW_DELETE_BASE + ITEMS_PER_PAGE) {
            int idx = this.currentPage * ITEMS_PER_PAGE + (id - BTN_ROW_DELETE_BASE);
            if (idx >= 0 && idx < this.dimensionWaypoints.size()) {
                WaypointManager.deleteWaypoint(this.dimensionWaypoints.get(idx).id);
                reloadDimensionList();
                rebuildButtons();
            }
        }
    }

    private void saveCurrentLocation() {
        if (this.mc == null || this.mc.thePlayer == null) {
            return;
        }
        String rawName = this.nameField != null ? this.nameField.getText().trim() : "";
        if (rawName.isEmpty()) {
            rawName = buildDefaultWaypointName();
        }
        int rgb = WaypointColors.getByIndex(this.selectedColorIndex).rgb;
        WaypointManager.addWaypoint(
                this.mc,
                rawName,
                this.mc.thePlayer.posX,
                this.mc.thePlayer.posY,
                this.mc.thePlayer.posZ,
                this.mc.thePlayer.dimension,
                this.selectedIcon,
                rgb
        );
        reloadDimensionList();
        this.currentPage = Math.max(0, getTotalPages() - 1);
        if (this.nameField != null) {
            this.nameField.setText(buildDefaultWaypointName());
        }
        rebuildButtons();
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            this.mc.displayGuiScreen(null);
            return;
        }
        if (this.nameField != null && this.nameField.isFocused()) {
            if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
                saveCurrentLocation();
                return;
            }
            this.nameField.textboxKeyTyped(typedChar, keyCode);
            return;
        }
        if (keyCode == LocatorKeyBindings.OPEN_WAYPOINTS.keyCode) {
            this.mc.displayGuiScreen(null);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (this.nameField != null) {
            this.nameField.mouseClicked(mouseX, mouseY, mouseButton);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawDefaultBackground();

        int panelLeft = (this.width - PANEL_WIDTH) / 2;
        int panelTop = 14;
        int listTop = 112;
        int rowHeight = 22;
        int footerY = Math.min(this.height - 30, listTop + ITEMS_PER_PAGE * rowHeight + 10);
        int panelBottom = footerY + 26;

        // Clean outer panel container
        drawRect(panelLeft, panelTop, panelLeft + PANEL_WIDTH, panelBottom, 0xCC11161F);
        drawRect(panelLeft, panelTop, panelLeft + PANEL_WIDTH, panelTop + 1, 0xFF334155);
        drawRect(panelLeft, panelBottom - 1, panelLeft + PANEL_WIDTH, panelBottom, 0xFF334155);
        drawRect(panelLeft, panelTop, panelLeft + 1, panelBottom, 0xFF334155);
        drawRect(panelLeft + PANEL_WIDTH - 1, panelTop, panelLeft + PANEL_WIDTH, panelBottom, 0xFF334155);

        // Title + current dimension subtitle (NO coordinates displayed)
        String title = StatCollector.translateToLocal("gui.btwlocator.title");
        String dimName = getDimensionDisplayName(getCurrentDimension());
        this.drawCenteredString(this.fontRenderer, title + "  -  " + dimName, this.width / 2, panelTop + 8, 0xF8FAFC);

        // Label above input box + live preview of chosen icon & color
        this.fontRenderer.drawStringWithShadow(
                StatCollector.translateToLocal("gui.btwlocator.name_label"),
                panelLeft + 10,
                39,
                0xCBD5E1
        );

        int previewRgb = WaypointColors.getByIndex(this.selectedColorIndex).rgb;
        int previewX = panelLeft + PANEL_WIDTH - 24;
        int previewY = 36;
        drawRect(previewX - 1, previewY - 1, previewX + 13, previewY + 13, 0xFF000000);
        drawRect(previewX, previewY, previewX + 12, previewY + 12, 0xFF1E293B);
        drawTintedIcon(this.selectedIcon.getTexture(), previewX + 1, previewY + 1, 10, 10, previewRgb, 1.0F);

        if (this.nameField != null) {
            this.nameField.drawTextBox();
        }

        // Divider between quick-save section and saved waypoint list
        drawRect(panelLeft + 10, 104, panelLeft + PANEL_WIDTH - 10, 105, 0xFF334155);

        // Waypoint rows (filtered by current dimension; NO raw X/Y/Z shown)
        if (this.dimensionWaypoints.isEmpty()) {
            this.drawCenteredString(
                    this.fontRenderer,
                    StatCollector.translateToLocal("gui.btwlocator.empty"),
                    this.width / 2,
                    listTop + 44,
                    0x94A3B8
            );
        } else {
            int startIndex = this.currentPage * ITEMS_PER_PAGE;
            int endIndex = Math.min(this.dimensionWaypoints.size(), startIndex + ITEMS_PER_PAGE);
            for (int i = startIndex; i < endIndex; i++) {
                int rowIdx = i - startIndex;
                int rowY = listTop + rowIdx * rowHeight;
                Waypoint wp = this.dimensionWaypoints.get(i);

                int rowBg = (rowIdx % 2 == 0) ? 0x661E293B : 0x44151D2B;
                drawRect(panelLeft + 10, rowY, panelLeft + PANEL_WIDTH - 10, rowY + 20, rowBg);

                float alpha = wp.visible ? 1.0F : 0.40F;
                int iconBoxX = panelLeft + 14;
                int iconBoxY = rowY + 4;
                drawRect(iconBoxX - 1, iconBoxY - 1, iconBoxX + 13, iconBoxY + 13, 0xFF000000);
                drawTintedIcon(wp.resolveIconType().getTexture(), iconBoxX, iconBoxY, 12, 12, wp.colorRGB, alpha);

                int textColor = wp.visible ? 0xF8FAFC : 0x64748B;
                String displayName = trimTextToWidth(wp.name, PANEL_WIDTH - 148);
                this.fontRenderer.drawStringWithShadow(displayName, iconBoxX + 18, rowY + 6, textColor);
            }
        }

        // Page indicator text
        String pageLabel = StatCollector.translateToLocalFormatted(
                "gui.btwlocator.page_info",
                Integer.valueOf(this.currentPage + 1),
                Integer.valueOf(getTotalPages())
        );
        this.drawCenteredString(this.fontRenderer, pageLabel, panelLeft + 198, footerY + 6, 0x94A3B8);

        // Restore GL state before drawing standard GuiButtons
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private String trimTextToWidth(String text, int maxWidth) {
        if (text == null) {
            return "";
        }
        if (this.fontRenderer.getStringWidth(text) <= maxWidth) {
            return text;
        }
        String suffix = "...";
        int limit = maxWidth - this.fontRenderer.getStringWidth(suffix);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (this.fontRenderer.getStringWidth(sb.toString() + c) > limit) {
                break;
            }
            sb.append(c);
        }
        return sb.toString() + suffix;
    }

    private String getDimensionDisplayName(int dimension) {
        if (dimension == 0) {
            return StatCollector.translateToLocal("gui.btwlocator.dimension.overworld");
        }
        if (dimension == -1) {
            return StatCollector.translateToLocal("gui.btwlocator.dimension.nether");
        }
        if (dimension == 1) {
            return StatCollector.translateToLocal("gui.btwlocator.dimension.end");
        }
        return StatCollector.translateToLocalFormatted("gui.btwlocator.dimension.other", Integer.valueOf(dimension));
    }

    private void drawTintedIcon(ResourceLocation texture, int x, int y, int w, int h, int rgb, float alpha) {
        float r = ((rgb >> 16) & 0xFF) / 255.0F;
        float g = ((rgb >> 8) & 0xFF) / 255.0F;
        float b = (rgb & 0xFF) / 255.0F;

        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glColor4f(r, g, b, alpha);

        this.mc.getTextureManager().bindTexture(texture);
        Tessellator tess = Tessellator.instance;
        tess.startDrawingQuads();
        tess.addVertexWithUV(x, y + h, this.zLevel, 0.0, 1.0);
        tess.addVertexWithUV(x + w, y + h, this.zLevel, 1.0, 1.0);
        tess.addVertexWithUV(x + w, y, this.zLevel, 1.0, 0.0);
        tess.addVertexWithUV(x, y, this.zLevel, 0.0, 0.0);
        tess.draw();

        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_BLEND);
    }
}
