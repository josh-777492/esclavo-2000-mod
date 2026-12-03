package com.esclavo2000.mod.client.gui;

import com.esclavo2000.mod.entity.EsclavoEntity;
import com.esclavo2000.mod.network.ModNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@SuppressWarnings("null")
public class EsclavoGamesScreen extends Screen {
    private static final int GRID_BOXES = 4;

    private final Screen parent;
    private final EsclavoEntity entity;
    private final Random random = new Random();

    private boolean timbiricheMode = false;
    private final String[] gatoBoard = {"", "", "", "", "", "", "", "", ""};
    private final Button[] gatoButtons = new Button[9];

    private final boolean[][] hLines = new boolean[GRID_BOXES + 1][GRID_BOXES];
    private final boolean[][] vLines = new boolean[GRID_BOXES][GRID_BOXES + 1];
    private final String[][] boxOwner = new String[GRID_BOXES][GRID_BOXES];
    private int playerScore = 0;
    private int botScore = 0;
    private boolean playerTurn = true;

    private String status = "Dificultad Normal - Elige Gato o Timbiriche.";

    public EsclavoGamesScreen(Screen parent, EsclavoEntity entity) {
        super(Component.literal("Jugar con " + entity.getName().getString()));
        this.parent = parent;
        this.entity = entity;
        resetTimbiriche();
    }

    @Override
    protected void init() {
        this.clearWidgets();
        int cx = this.width / 2;

        if (!timbiricheMode) {
            int top = 54;
            for (int i = 0; i < 9; i++) {
                final int idx = i;
                int r = i / 3;
                int c = i % 3;
                gatoButtons[i] = Button.builder(
                        Component.literal(gatoBoard[i].isEmpty() ? "-" : gatoBoard[i]),
                        btn -> playGatoCell(idx)
                ).bounds(cx - 48 + c * 32, top + r * 24, 30, 22).build();
                this.addRenderableWidget(gatoButtons[i]);
            }

            this.addRenderableWidget(Button.builder(Component.literal("Reiniciar Gato"), btn -> resetGato())
                    .bounds(cx - 105, top + 82, 100, 20).build());

            this.addRenderableWidget(Button.builder(Component.literal("Jugar Timbiriche"), btn -> {
                timbiricheMode = true;
                resetTimbiriche();
                this.init();
            }).bounds(cx + 5, top + 82, 100, 20).build());

            this.addRenderableWidget(Button.builder(Component.literal("Volver"), btn -> {
                if (this.minecraft != null) this.minecraft.setScreen(this.parent);
            }).bounds(cx - 45, top + 108, 90, 20).build());
        } else {
            int controlsY = 54 + GRID_BOXES * 28 + 18;
            this.addRenderableWidget(Button.builder(Component.literal("Reiniciar"), btn -> resetTimbiriche())
                    .bounds(cx - 105, controlsY, 66, 20).build());

            this.addRenderableWidget(Button.builder(Component.literal("Gato 3x3"), btn -> {
                timbiricheMode = false;
                this.init();
            }).bounds(cx - 33, controlsY, 66, 20).build());

            this.addRenderableWidget(Button.builder(Component.literal("Volver"), btn -> {
                if (this.minecraft != null) this.minecraft.setScreen(this.parent);
            }).bounds(cx + 39, controlsY, 66, 20).build());
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (timbiricheMode && button == 0 && playerTurn) {
            int startX = this.width / 2 - 56;
            int startY = 54;
            int step = 28;

            for (int r = 0; r <= GRID_BOXES; r++) {
                for (int c = 0; c < GRID_BOXES; c++) {
                    int x1 = startX + c * step + 2;
                    int x2 = startX + (c + 1) * step - 2;
                    int y = startY + r * step;
                    if (mouseX >= x1 && mouseX <= x2 && Math.abs(mouseY - y) <= 8) {
                        clickHLine(r, c);
                        return true;
                    }
                }
            }

            for (int r = 0; r < GRID_BOXES; r++) {
                for (int c = 0; c <= GRID_BOXES; c++) {
                    int x = startX + c * step;
                    int y1 = startY + r * step + 2;
                    int y2 = startY + (r + 1) * step - 2;
                    if (Math.abs(mouseX - x) <= 8 && mouseY >= y1 && mouseY <= y2) {
                        clickVLine(r, c);
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    // IA Gato en Dificultad Normal: gana si puede, bloquea 70% de veces, y explora casillas
    private void playGatoCell(int idx) {
        if (!gatoBoard[idx].isEmpty() || checkWin("X") || checkWin("O")) return;
        gatoBoard[idx] = "X";
        gatoButtons[idx].setMessage(Component.literal("X"));

        if (checkWin("X")) {
            this.status = "¡Ganaste la partida de Gato!";
            ModNetwork.sendToServer(entity.getId(), "GAME_DECISION", "GATO", "Jugador ganó");
            return;
        }

        int move = findNormalGatoMove();
        if (move != -1) {
            gatoBoard[move] = "O";
            gatoButtons[move].setMessage(Component.literal("O"));
            ModNetwork.sendToServer(entity.getId(), "GAME_DECISION", "GATO", "Bot (Normal) jugó casilla " + move);
            if (checkWin("O")) {
                this.status = this.entity.getName().getString() + " ganó esta ronda.";
                return;
            }
        }

        this.status = isBoardFull() ? "Empate." : "Tu turno (X).";
    }

    private int findNormalGatoMove() {
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < 9; i++) if (gatoBoard[i].isEmpty()) free.add(i);
        if (free.isEmpty()) return -1;

        // 1. Si el bot puede ganar en este turno, lo hace (85% probabilidad)
        if (random.nextInt(100) < 85) {
            for (int cell : free) {
                gatoBoard[cell] = "O";
                boolean wins = checkWin("O");
                gatoBoard[cell] = "";
                if (wins) return cell;
            }
        }

        // 2. Si el jugador va a ganar, lo bloquea (70% probabilidad en modo Normal)
        if (random.nextInt(100) < 70) {
            for (int cell : free) {
                gatoBoard[cell] = "X";
                boolean blocks = checkWin("X");
                gatoBoard[cell] = "";
                if (blocks) return cell;
            }
        }

        // 3. Prioriza el centro si está libre (60% probabilidad) o elige una casilla libre
        if (gatoBoard[4].isEmpty() && random.nextInt(100) < 60) {
            return 4;
        }
        return free.get(random.nextInt(free.size()));
    }

    private boolean isBoardFull() {
        for (String cell : gatoBoard) if (cell.isEmpty()) return false;
        return true;
    }

    private boolean checkWin(String s) {
        int[][] lines = {{0,1,2},{3,4,5},{6,7,8},{0,3,6},{1,4,7},{2,5,8},{0,4,8},{2,4,6}};
        for (int[] l : lines) {
            if (s.equals(gatoBoard[l[0]]) && s.equals(gatoBoard[l[1]]) && s.equals(gatoBoard[l[2]])) return true;
        }
        return false;
    }

    private void resetGato() {
        for (int i = 0; i < 9; i++) {
            gatoBoard[i] = "";
            if (gatoButtons[i] != null) gatoButtons[i].setMessage(Component.literal("-"));
        }
        this.status = "Gato (Normal) reiniciado. Tu turno (X).";
    }

    private void resetTimbiriche() {
        for (int r = 0; r <= GRID_BOXES; r++) for (int c = 0; c < GRID_BOXES; c++) hLines[r][c] = false;
        for (int r = 0; r < GRID_BOXES; r++) for (int c = 0; c <= GRID_BOXES; c++) vLines[r][c] = false;
        for (int r = 0; r < GRID_BOXES; r++) for (int c = 0; c < GRID_BOXES; c++) boxOwner[r][c] = "";
        playerScore = 0;
        botScore = 0;
        playerTurn = true;
        this.status = "Timbiriche (Normal) - Tú: 0 | Bot: 0";
    }

    private void clickHLine(int r, int c) {
        if (!playerTurn || hLines[r][c]) return;
        hLines[r][c] = true;
        int closed = claimCompletedBoxes("TÚ");
        playerScore += closed;
        if (isTimbiricheFinished()) { finishTimbiriche(); return; }
        if (closed == 0) {
            playerTurn = false;
            runBotTimbiricheTurn();
        } else {
            this.status = "¡Cerraste " + closed + " cuadro(s)! Repites. Tú: " + playerScore + " | Bot: " + botScore;
        }
    }

    private void clickVLine(int r, int c) {
        if (!playerTurn || vLines[r][c]) return;
        vLines[r][c] = true;
        int closed = claimCompletedBoxes("TÚ");
        playerScore += closed;
        if (isTimbiricheFinished()) { finishTimbiriche(); return; }
        if (closed == 0) {
            playerTurn = false;
            runBotTimbiricheTurn();
        } else {
            this.status = "¡Cerraste " + closed + " cuadro(s)! Repites. Tú: " + playerScore + " | Bot: " + botScore;
        }
    }

    // IA Timbiriche en Dificultad Normal:
    // 1. Cierra cuadros de 3 lados disponibles.
    // 2. Evita regalar cuadros de 3 lados al jugador (safe moves) el 80% de las veces.
    private void runBotTimbiricheTurn() {
        while (!playerTurn && !isTimbiricheFinished()) {
            List<int[]> moves = getAvailableMoves();
            if (moves.isEmpty()) break;

            int[] chosenMove = pickNormalTimbiricheMove(moves);
            if (chosenMove[0] == 0) hLines[chosenMove[1]][chosenMove[2]] = true;
            else vLines[chosenMove[1]][chosenMove[2]] = true;

            int closed = claimCompletedBoxes("BOT");
            botScore += closed;
            ModNetwork.sendToServer(entity.getId(), "GAME_DECISION", "TIMBIRICHE",
                    "Bot (Normal) trazó (" + chosenMove[1] + "," + chosenMove[2] + "), puntos: " + closed);

            if (isTimbiricheFinished()) { finishTimbiriche(); return; }
            if (closed == 0) {
                playerTurn = true;
                this.status = "Tu turno. Tú: " + playerScore + " | Bot: " + botScore;
            }
        }
    }

    private int[] pickNormalTimbiricheMove(List<int[]> moves) {
        List<int[]> scoringMoves = new ArrayList<>();
        List<int[]> safeMoves = new ArrayList<>();

        for (int[] m : moves) {
            int maxSidesCreated = evaluateMoveMaxBoxSides(m);
            if (maxSidesCreated == 4) {
                scoringMoves.add(m);
            } else if (maxSidesCreated <= 2) {
                safeMoves.add(m);
            }
        }

        if (!scoringMoves.isEmpty()) {
            return scoringMoves.get(random.nextInt(scoringMoves.size()));
        }
        if (!safeMoves.isEmpty() && random.nextInt(100) < 80) {
            return safeMoves.get(random.nextInt(safeMoves.size()));
        }
        return moves.get(random.nextInt(moves.size()));
    }

    private int evaluateMoveMaxBoxSides(int[] m) {
        int type = m[0];
        int r = m[1];
        int c = m[2];
        if (type == 0) hLines[r][c] = true;
        else vLines[r][c] = true;

        int maxSides = 0;
        for (int br = 0; br < GRID_BOXES; br++) {
            for (int bc = 0; bc < GRID_BOXES; bc++) {
                if (boxOwner[br][bc].isEmpty()) {
                    int sides = (hLines[br][bc] ? 1 : 0)
                            + (hLines[br + 1][bc] ? 1 : 0)
                            + (vLines[br][bc] ? 1 : 0)
                            + (vLines[br][bc + 1] ? 1 : 0);
                    if (sides > maxSides) maxSides = sides;
                }
            }
        }

        if (type == 0) hLines[r][c] = false;
        else vLines[r][c] = false;
        return maxSides;
    }

    private List<int[]> getAvailableMoves() {
        List<int[]> moves = new ArrayList<>();
        for (int r = 0; r <= GRID_BOXES; r++) for (int c = 0; c < GRID_BOXES; c++) if (!hLines[r][c]) moves.add(new int[]{0, r, c});
        for (int r = 0; r < GRID_BOXES; r++) for (int c = 0; c <= GRID_BOXES; c++) if (!vLines[r][c]) moves.add(new int[]{1, r, c});
        return moves;
    }

    private int claimCompletedBoxes(String owner) {
        int newlyClosed = 0;
        for (int r = 0; r < GRID_BOXES; r++) {
            for (int c = 0; c < GRID_BOXES; c++) {
                if (boxOwner[r][c].isEmpty() && hLines[r][c] && hLines[r + 1][c] && vLines[r][c] && vLines[r][c + 1]) {
                    boxOwner[r][c] = owner;
                    newlyClosed++;
                }
            }
        }
        return newlyClosed;
    }

    private boolean isTimbiricheFinished() {
        for (int r = 0; r < GRID_BOXES; r++) for (int c = 0; c < GRID_BOXES; c++) if (boxOwner[r][c].isEmpty()) return false;
        return true;
    }

    private void finishTimbiriche() {
        if (playerScore > botScore) this.status = "¡Ganaste Timbiriche! Tú: " + playerScore + " vs Bot: " + botScore;
        else if (botScore > playerScore) this.status = this.entity.getName().getString() + " ganó (" + botScore + " a " + playerScore + ").";
        else this.status = "Empate (" + playerScore + " - " + botScore + ").";
    }

    @Override
    protected void renderBlurredBackground(float partialTick) {
    }

    @Override
    public void renderBackground(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x77000000);
    }

    @Override
    public void render(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 16, 0x58A6FF);
        graphics.drawCenteredString(this.font, this.status, this.width / 2, 32, 0xFFFFFF);

        if (timbiricheMode) {
            int startX = this.width / 2 - 56;
            int startY = 54;
            int step = 28;

            for (int r = 0; r < GRID_BOXES; r++) {
                for (int c = 0; c < GRID_BOXES; c++) {
                    if (!boxOwner[r][c].isEmpty()) {
                        boolean isPlayer = "TÚ".equals(boxOwner[r][c]);
                        int bg = isPlayer ? 0x663FB950 : 0x66FF6B6B;
                        graphics.fill(startX + c * step + 3, startY + r * step + 3, startX + (c + 1) * step - 3, startY + (r + 1) * step - 3, bg);
                        graphics.drawCenteredString(this.font, isPlayer ? "TÚ" : "BOT", startX + c * step + 14, startY + r * step + 10, 0xFFFFFF);
                    }
                }
            }

            for (int r = 0; r <= GRID_BOXES; r++) {
                for (int c = 0; c < GRID_BOXES; c++) {
                    int x1 = startX + c * step + 3;
                    int x2 = startX + (c + 1) * step - 3;
                    int y = startY + r * step;
                    graphics.fill(x1, y - 1, x2, y + 2, hLines[r][c] ? 0xFF58A6FF : 0x66FFFFFF);
                }
            }

            for (int r = 0; r < GRID_BOXES; r++) {
                for (int c = 0; c <= GRID_BOXES; c++) {
                    int x = startX + c * step;
                    int y1 = startY + r * step + 3;
                    int y2 = startY + (r + 1) * step - 3;
                    graphics.fill(x - 1, y1, x + 2, y2, vLines[r][c] ? 0xFF58A6FF : 0x66FFFFFF);
                }
            }

            for (int r = 0; r <= GRID_BOXES; r++) {
                for (int c = 0; c <= GRID_BOXES; c++) {
                    int px = startX + c * step;
                    int py = startY + r * step;
                    graphics.fill(px - 2, py - 2, px + 3, py + 3, 0xFFFFFFFF);
                }
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}