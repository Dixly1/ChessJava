import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;

public class ChessGame extends JFrame {

    // ── Constants ──────────────────────────────────────────────
    static final int SQ   = 72;
    static final int SIZE = SQ * 8;

    static final Color LIGHT     = new Color(234, 236, 255);
    static final Color DARK      = new Color(99, 102, 241);
    static final Color SEL_COL   = new Color(6,  182, 212, 160);
    static final Color MOVE_COL  = new Color(99, 102, 241, 100);
    static final Color CHECK_COL = new Color(239, 68, 68, 180);
    static final Color BG        = new Color(15,  23, 42);
    static final Color TEXT_COL  = new Color(248, 250, 252);
    static final Color DIM_COL   = new Color(100, 116, 139);

    // ── Piece types ────────────────────────────────────────────
    static final int EMPTY = 0, PAWN = 1, KNIGHT = 2, BISHOP = 3,
                     ROOK  = 4, QUEEN = 5, KING = 6;
    static final int WHITE = 1, BLACK = -1;

    // board[row][col]: positive = white, negative = black, 0 = empty
    int[][] board = new int[8][8];
    int selectedR = -1, selectedC = -1;
    List<int[]> validMoves = new ArrayList<>();
    int turn = WHITE;
    boolean whiteInCheck = false, blackInCheck = false;
    boolean whiteCheckmate = false, blackCheckmate = false;
    boolean stalemate = false;
    int[] lastFrom = null, lastTo = null;
    // En passant target square
    int epRow = -1, epCol = -1;

    JPanel boardPanel;
    JLabel statusLabel;
    JButton newGameBtn;

    // Unicode chess pieces
    static final String[] WHITE_PIECES = {"", "♙", "♘", "♗", "♖", "♕", "♔"};
    static final String[] BLACK_PIECES = {"", "♟", "♞", "♝", "♜", "♛", "♚"};

    public ChessGame() {
        setTitle("Chess — Adam Aougar");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setResizable(false);
        getContentPane().setBackground(BG);
        setLayout(new BorderLayout(0, 0));

        // Top bar
        JPanel top = new JPanel(new BorderLayout());
        top.setBackground(new Color(22, 33, 62));
        top.setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 20));

        JLabel title = new JLabel("♔  CHESS");
        title.setFont(new Font("Serif", Font.BOLD, 22));
        title.setForeground(new Color(99, 102, 241));
        top.add(title, BorderLayout.WEST);

        newGameBtn = new JButton("New Game");
        newGameBtn.setFont(new Font("SansSerif", Font.BOLD, 13));
        newGameBtn.setBackground(new Color(99, 102, 241));
        newGameBtn.setForeground(Color.WHITE);
        newGameBtn.setBorderPainted(false);
        newGameBtn.setFocusPainted(false);
        newGameBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        newGameBtn.addActionListener(e -> { initBoard(); boardPanel.repaint(); updateStatus(); });
        top.add(newGameBtn, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        // Board
        boardPanel = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                drawBoard((Graphics2D) g);
            }
        };
        boardPanel.setPreferredSize(new Dimension(SIZE + 30, SIZE + 30));
        boardPanel.setBackground(BG);
        boardPanel.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { handleClick(e.getX(), e.getY()); }
        });
        add(boardPanel, BorderLayout.CENTER);

        // Status bar
        JPanel bot = new JPanel(new FlowLayout(FlowLayout.CENTER));
        bot.setBackground(new Color(22, 33, 62));
        bot.setBorder(BorderFactory.createEmptyBorder(8, 20, 8, 20));
        statusLabel = new JLabel("White's turn");
        statusLabel.setFont(new Font("SansSerif", Font.BOLD, 15));
        statusLabel.setForeground(TEXT_COL);
        bot.add(statusLabel);
        add(bot, BorderLayout.SOUTH);

        initBoard();
        pack();
        setLocationRelativeTo(null);
        setVisible(true);
    }

    void initBoard() {
        board = new int[8][8];
        int[] backRank = {ROOK, KNIGHT, BISHOP, QUEEN, KING, BISHOP, KNIGHT, ROOK};
        for (int c = 0; c < 8; c++) {
            board[0][c] = -backRank[c];   // black back rank
            board[1][c] = -PAWN;           // black pawns
            board[6][c] =  PAWN;           // white pawns
            board[7][c] =  backRank[c];    // white back rank
        }
        turn = WHITE; selectedR = -1; selectedC = -1;
        validMoves.clear(); lastFrom = null; lastTo = null;
        whiteInCheck = false; blackInCheck = false;
        whiteCheckmate = false; blackCheckmate = false;
        stalemate = false; epRow = -1; epCol = -1;
        updateStatus();
    }

    // ── Move generation ─────────────────────────────────────────

    List<int[]> getMoves(int r, int c, boolean checkSafety) {
        List<int[]> moves = new ArrayList<>();
        int piece = board[r][c];
        if (piece == 0) return moves;
        int color = piece > 0 ? WHITE : BLACK;
        int type  = Math.abs(piece);

        switch (type) {
            case PAWN:   addPawnMoves(moves, r, c, color); break;
            case KNIGHT: addKnightMoves(moves, r, c, color); break;
            case BISHOP: addSlidingMoves(moves, r, c, color, new int[][]{{1,1},{1,-1},{-1,1},{-1,-1}}); break;
            case ROOK:   addSlidingMoves(moves, r, c, color, new int[][]{{1,0},{-1,0},{0,1},{0,-1}}); break;
            case QUEEN:  addSlidingMoves(moves, r, c, color, new int[][]{{1,1},{1,-1},{-1,1},{-1,-1},{1,0},{-1,0},{0,1},{0,-1}}); break;
            case KING:   addKingMoves(moves, r, c, color); break;
        }

        if (checkSafety) {
            moves.removeIf(m -> leavesKingInCheck(r, c, m[0], m[1], color));
        }
        return moves;
    }

    void addPawnMoves(List<int[]> moves, int r, int c, int color) {
        int dir = (color == WHITE) ? -1 : 1;
        int startRow = (color == WHITE) ? 6 : 1;
        // Forward
        if (inBounds(r+dir,c) && board[r+dir][c] == 0) {
            moves.add(new int[]{r+dir, c});
            if (r == startRow && board[r+2*dir][c] == 0)
                moves.add(new int[]{r+2*dir, c});
        }
        // Captures
        for (int dc : new int[]{-1, 1}) {
            if (inBounds(r+dir, c+dc)) {
                int target = board[r+dir][c+dc];
                if (target != 0 && Integer.signum(target) != color)
                    moves.add(new int[]{r+dir, c+dc});
                // En passant
                if (r+dir == epRow && c+dc == epCol)
                    moves.add(new int[]{r+dir, c+dc, 1}); // flag=1 means en passant
            }
        }
    }

    void addKnightMoves(List<int[]> moves, int r, int c, int color) {
        int[][] jumps = {{-2,-1},{-2,1},{-1,-2},{-1,2},{1,-2},{1,2},{2,-1},{2,1}};
        for (int[] j : jumps) {
            int nr = r+j[0], nc = c+j[1];
            if (inBounds(nr,nc) && Integer.signum(board[nr][nc]) != color)
                moves.add(new int[]{nr, nc});
        }
    }

    void addSlidingMoves(List<int[]> moves, int r, int c, int color, int[][] dirs) {
        for (int[] d : dirs) {
            int nr = r+d[0], nc = c+d[1];
            while (inBounds(nr,nc)) {
                int t = board[nr][nc];
                if (t == 0) { moves.add(new int[]{nr, nc}); }
                else { if (Integer.signum(t) != color) moves.add(new int[]{nr, nc}); break; }
                nr += d[0]; nc += d[1];
            }
        }
    }

    void addKingMoves(List<int[]> moves, int r, int c, int color) {
        for (int dr = -1; dr <= 1; dr++)
            for (int dc = -1; dc <= 1; dc++)
                if ((dr|dc) != 0 && inBounds(r+dr,c+dc) && Integer.signum(board[r+dr][c+dc]) != color)
                    moves.add(new int[]{r+dr, c+dc});
        // Castling
        if (!isInCheck(color)) {
            int row = (color == WHITE) ? 7 : 0;
            if (r == row && c == 4) {
                // King-side
                if (board[row][7] == color*ROOK && board[row][5]==0 && board[row][6]==0
                        && !squareAttacked(row,5,color) && !squareAttacked(row,6,color))
                    moves.add(new int[]{row, 6, 2}); // flag=2 king-side castle
                // Queen-side
                if (board[row][0] == color*ROOK && board[row][1]==0 && board[row][2]==0 && board[row][3]==0
                        && !squareAttacked(row,3,color) && !squareAttacked(row,2,color))
                    moves.add(new int[]{row, 2, 3}); // flag=3 queen-side castle
            }
        }
    }

    boolean leavesKingInCheck(int fr, int fc, int tr, int tc, int color) {
        int savedFr = board[fr][fc], savedTr = board[tr][tc];
        int savedEpRow = epRow, savedEpCol = epCol;
        int capturedR = tr, capturedC = tc, savedCap = board[tr][tc];

        board[tr][tc] = board[fr][fc];
        board[fr][fc] = 0;

        // En passant capture
        if (Math.abs(savedFr) == PAWN && tr == epRow && tc == epCol && savedTr == 0) {
            int capR = fr; // captured pawn is on same row as from, same col as to
            capturedR = capR; capturedC = tc;
            savedCap = board[capR][tc];
            board[capR][tc] = 0;
        }

        boolean inCheck = isInCheck(color);

        board[fr][fc] = savedFr;
        board[tr][tc] = savedTr;
        board[capturedR][capturedC] = savedCap;
        epRow = savedEpRow; epCol = savedEpCol;

        return inCheck;
    }

    boolean isInCheck(int color) {
        // Find king
        int kr = -1, kc = -1;
        for (int r = 0; r < 8; r++)
            for (int c = 0; c < 8; c++)
                if (board[r][c] == color * KING) { kr = r; kc = c; }
        if (kr == -1) return false;
        return squareAttacked(kr, kc, color);
    }

    boolean squareAttacked(int r, int c, int byOpponent) {
        int opp = -byOpponent;
        // Check all opponent pieces
        for (int fr = 0; fr < 8; fr++)
            for (int fc = 0; fc < 8; fc++) {
                int p = board[fr][fc];
                if (p == 0 || Integer.signum(p) != opp) continue;
                List<int[]> raw = getMoves(fr, fc, false);
                for (int[] m : raw) if (m[0]==r && m[1]==c) return true;
            }
        return false;
    }

    boolean hasAnyMove(int color) {
        for (int r = 0; r < 8; r++)
            for (int c = 0; c < 8; c++)
                if (Integer.signum(board[r][c]) == color && !getMoves(r,c,true).isEmpty())
                    return true;
        return false;
    }

    // ── Click handling ──────────────────────────────────────────

    void handleClick(int px, int py) {
        if (whiteCheckmate || blackCheckmate || stalemate) return;
        int offX = 15, offY = 15;
        int c = (px - offX) / SQ, r = (py - offY) / SQ;
        if (!inBounds(r,c)) return;

        // Try to execute a move
        if (selectedR >= 0) {
            for (int[] m : validMoves) {
                if (m[0] == r && m[1] == c) {
                    executeMove(selectedR, selectedC, r, c, m);
                    selectedR = -1; selectedC = -1; validMoves.clear();
                    boardPanel.repaint();
                    return;
                }
            }
        }

        // Select piece
        if (Integer.signum(board[r][c]) == turn) {
            selectedR = r; selectedC = c;
            validMoves = getMoves(r, c, true);
        } else {
            selectedR = -1; selectedC = -1; validMoves.clear();
        }
        boardPanel.repaint();
    }

    void executeMove(int fr, int fc, int tr, int tc, int[] moveData) {
        int piece = board[fr][fc];
        int type  = Math.abs(piece);
        int color = Integer.signum(piece);
        int flag  = moveData.length > 2 ? moveData[2] : 0;

        lastFrom = new int[]{fr, fc};
        lastTo   = new int[]{tr, tc};

        epRow = -1; epCol = -1; // reset en passant

        // En passant capture
        if (type == PAWN && flag == 1) {
            board[fr][tc] = 0; // remove captured pawn
        }

        // Double pawn push → set en passant target
        if (type == PAWN && Math.abs(tr - fr) == 2) {
            epRow = (fr + tr) / 2;
            epCol = fc;
        }

        // Castling
        if (type == KING && flag == 2) { // king-side
            board[tr][5] = board[tr][7]; board[tr][7] = 0;
        }
        if (type == KING && flag == 3) { // queen-side
            board[tr][3] = board[tr][0]; board[tr][0] = 0;
        }

        board[tr][tc] = board[fr][fc];
        board[fr][fc] = 0;

        // Pawn promotion
        if (type == PAWN && (tr == 0 || tr == 7)) {
            board[tr][tc] = color * QUEEN; // auto-promote to queen
        }

        turn = -turn;

        // Update check/checkmate/stalemate
        whiteInCheck = isInCheck(WHITE);
        blackInCheck = isInCheck(BLACK);
        boolean canMove = hasAnyMove(turn);
        if (!canMove) {
            if (turn == WHITE && whiteInCheck) whiteCheckmate = true;
            else if (turn == BLACK && blackInCheck) blackCheckmate = true;
            else stalemate = true;
        }
        updateStatus();
    }

    // ── Drawing ─────────────────────────────────────────────────

    void drawBoard(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int offX = 15, offY = 15;

        // Board shadow
        g.setColor(new Color(99,102,241,30));
        g.fillRoundRect(offX-4, offY-4, SIZE+8, SIZE+8, 10, 10);

        // Squares
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                int x = offX + c*SQ, y = offY + r*SQ;
                boolean light = (r+c)%2==0;
                g.setColor(light ? LIGHT : DARK);
                g.fillRect(x, y, SQ, SQ);

                // Last move highlight
                if (lastFrom!=null && lastFrom[0]==r && lastFrom[1]==c ||
                    lastTo  !=null && lastTo[0]  ==r && lastTo[1]  ==c) {
                    g.setColor(new Color(250,204,21,80));
                    g.fillRect(x, y, SQ, SQ);
                }

                // Check highlight
                int p = board[r][c];
                if (Math.abs(p)==KING) {
                    int col = Integer.signum(p);
                    if ((col==WHITE&&whiteInCheck)||(col==BLACK&&blackInCheck)) {
                        g.setColor(CHECK_COL);
                        g.fillRect(x, y, SQ, SQ);
                    }
                }

                // Selection
                if (r==selectedR && c==selectedC) {
                    g.setColor(SEL_COL);
                    g.fillRect(x, y, SQ, SQ);
                }

                // Valid move dots
                for (int[] m : validMoves) {
                    if (m[0]==r && m[1]==c) {
                        if (board[r][c] != 0) {
                            // Capture ring
                            g.setColor(new Color(239,68,68,140));
                            g.setStroke(new BasicStroke(4));
                            g.drawOval(x+4, y+4, SQ-8, SQ-8);
                            g.setStroke(new BasicStroke(1));
                        } else {
                            g.setColor(MOVE_COL);
                            g.fillOval(x+SQ/2-10, y+SQ/2-10, 20, 20);
                        }
                    }
                }
            }
        }

        // Border
        g.setColor(new Color(99,102,241,120));
        g.setStroke(new BasicStroke(2));
        g.drawRect(offX, offY, SIZE, SIZE);
        g.setStroke(new BasicStroke(1));

        // Rank/File labels
        g.setFont(new Font("Monospaced", Font.BOLD, 11));
        for (int i = 0; i < 8; i++) {
            g.setColor(DIM_COL);
            g.drawString(String.valueOf((char)('a'+i)), offX + i*SQ + SQ/2-4, offY+SIZE+14);
            g.drawString(String.valueOf(8-i), offX-12, offY + i*SQ + SQ/2+5);
        }

        // Pieces
        g.setFont(new Font("Serif", Font.PLAIN, 52));
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                int piece = board[r][c];
                if (piece == 0) continue;
                int type  = Math.abs(piece);
                int color = Integer.signum(piece);
                String symbol = color == WHITE ? WHITE_PIECES[type] : BLACK_PIECES[type];
                int x = offX + c*SQ, y = offY + r*SQ;

                // Shadow
                g.setColor(new Color(0,0,0,60));
                g.drawString(symbol, x+10, y+SQ-8);
                // Piece
                g.setColor(color == WHITE ? new Color(255,255,255) : new Color(20,20,40));
                g.drawString(symbol, x+9, y+SQ-9);
            }
        }

        // End game overlay
        if (whiteCheckmate || blackCheckmate || stalemate) {
            g.setColor(new Color(0,0,0,160));
            g.fillRect(offX, offY, SIZE, SIZE);
            g.setColor(new Color(99,102,241));
            g.setFont(new Font("Serif", Font.BOLD, 38));
            String msg = whiteCheckmate ? "Black Wins!" : blackCheckmate ? "White Wins!" : "Stalemate!";
            FontMetrics fm = g.getFontMetrics();
            g.drawString(msg, offX+(SIZE-fm.stringWidth(msg))/2, offY+SIZE/2-10);
            g.setColor(new Color(148,163,184));
            g.setFont(new Font("SansSerif", Font.PLAIN, 16));
            String sub = "Click 'New Game' to play again";
            g.drawString(sub, offX+(SIZE-g.getFontMetrics().stringWidth(sub))/2, offY+SIZE/2+28);
        }
    }

    void updateStatus() {
        if (whiteCheckmate)     statusLabel.setText("Checkmate! Black wins!");
        else if (blackCheckmate) statusLabel.setText("Checkmate! White wins!");
        else if (stalemate)      statusLabel.setText("Stalemate — Draw!");
        else if (turn==WHITE&&whiteInCheck) statusLabel.setText("White is in CHECK !");
        else if (turn==BLACK&&blackInCheck) statusLabel.setText("Black is in CHECK !");
        else statusLabel.setText(turn == WHITE ? "White's turn" : "Black's turn");
    }

    boolean inBounds(int r, int c) { return r>=0&&r<8&&c>=0&&c<8; }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(ChessGame::new);
    }
}
