package com.example.candycrush;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Point;
import android.graphics.RectF;
import android.os.Bundle;
import android.os.Handler;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class MainActivity extends AppCompatActivity {
    
    private GameBoardView gameBoardView;
    private TextView scoreTextView;
    private TextView movesTextView;
    private TextView targetScoreTextView;
    private Button resetButton;
    private int score = 0;
    private int movesLeft = 20;
    private int targetScore = 1000;
    private SharedPreferences prefs;
    private static final String PREFS_NAME = "CandyCrushPrefs";
    private static final String HIGH_SCORE_KEY = "highScore";
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        
        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        
        gameBoardView = findViewById(R.id.gameBoardView);
        scoreTextView = findViewById(R.id.scoreTextView);
        movesTextView = findViewById(R.id.movesTextView);
        targetScoreTextView = findViewById(R.id.targetScoreTextView);
        resetButton = findViewById(R.id.resetButton);
        
        updateUI();
        
        gameBoardView.setGameListener(new GameBoardView.GameListener() {
            @Override
            public void onMatch(int points) {
                score += points;
                movesLeft--;
                updateUI();
                
                if (score >= targetScore) {
                    showWinDialog();
                } else if (movesLeft <= 0) {
                    showGameOverDialog();
                }
            }
            
            @Override
            public void onInvalidMove() {
                movesLeft--;
                updateUI();
                
                if (movesLeft <= 0) {
                    showGameOverDialog();
                }
            }
        });
        
        resetButton.setOnClickListener(v -> resetGame());
        
        // Initialize game
        resetGame();
    }
    
    private void updateUI() {
        scoreTextView.setText("Score: " + score);
        movesTextView.setText("Moves: " + movesLeft);
        targetScoreTextView.setText("Target: " + targetScore);
    }
    
    private void resetGame() {
        score = 0;
        movesLeft = 20;
        targetScore = 1000;
        gameBoardView.resetBoard();
        updateUI();
    }
    
    private void showWinDialog() {
        int highScore = prefs.getInt(HIGH_SCORE_KEY, 0);
        if (score > highScore) {
            prefs.edit().putInt(HIGH_SCORE_KEY, score).apply();
            highScore = score;
        }
        
        new AlertDialog.Builder(this)
            .setTitle("You Win!")
            .setMessage("Congratulations! You reached the target!\n\n" +
                       "Your Score: " + score + "\n" +
                       "High Score: " + highScore)
            .setPositiveButton("Play Again", (dialog, which) -> resetGame())
            .setNegativeButton("Exit", (dialog, which) -> finish())
            .setCancelable(false)
            .show();
    }
    
    private void showGameOverDialog() {
        int highScore = prefs.getInt(HIGH_SCORE_KEY, 0);
        if (score > highScore) {
            prefs.edit().putInt(HIGH_SCORE_KEY, score).apply();
            highScore = score;
        }
        
        new AlertDialog.Builder(this)
            .setTitle("Game Over")
            .setMessage("No more moves left!\n\n" +
                       "Your Score: " + score + "\n" +
                       "High Score: " + highScore + "\n" +
                       "Target was: " + targetScore)
            .setPositiveButton("Try Again", (dialog, which) -> resetGame())
            .setNegativeButton("Exit", (dialog, which) -> finish())
            .setCancelable(false)
            .show();
    }
    
    public static class GameBoardView extends View {
        
        private static final int BOARD_SIZE = 8;
        private static final int CANDY_TYPES = 6;
        private static final int EMPTY = -1;
        
        private int[][] board;
        private float cellSize;
        private Paint[] candyPaints;
        private Paint selectedPaint;
        private Paint gridPaint;
        private Paint textPaint;
        
        private int selectedRow = -1;
        private int selectedCol = -1;
        private GameListener gameListener;
        private boolean isAnimating = false;
        private List<Animation> animations = new ArrayList<>();
        private Random random = new Random();
        private Handler handler = new Handler();
        
        private int[] candyColors = {
            Color.RED, Color.BLUE, Color.GREEN, Color.YELLOW, Color.MAGENTA, Color.CYAN
        };
        
        public interface GameListener {
            void onMatch(int points);
            void onInvalidMove();
        }
        
        public GameBoardView(Context context) {
            super(context);
            init();
        }
        
        public GameBoardView(Context context, AttributeSet attrs) {
            super(context, attrs);
            init();
        }
        
        private void init() {
            candyPaints = new Paint[CANDY_TYPES];
            for (int i = 0; i < CANDY_TYPES; i++) {
                candyPaints[i] = new Paint();
                candyPaints[i].setColor(candyColors[i]);
                candyPaints[i].setStyle(Paint.Style.FILL);
                candyPaints[i].setAntiAlias(true);
            }
            
            selectedPaint = new Paint();
            selectedPaint.setColor(Color.WHITE);
            selectedPaint.setStyle(Paint.Style.STROKE);
            selectedPaint.setStrokeWidth(8);
            selectedPaint.setAntiAlias(true);
            
            gridPaint = new Paint();
            gridPaint.setColor(Color.GRAY);
            gridPaint.setStyle(Paint.Style.STROKE);
            gridPaint.setStrokeWidth(2);
            gridPaint.setAntiAlias(true);
            
            textPaint = new Paint();
            textPaint.setColor(Color.BLACK);
            textPaint.setTextSize(40);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setAntiAlias(true);
            
            board = new int[BOARD_SIZE][BOARD_SIZE];
            resetBoard();
        }
        
        public void resetBoard() {
            do {
                for (int row = 0; row < BOARD_SIZE; row++) {
                    for (int col = 0; col < BOARD_SIZE; col++) {
                        board[row][col] = random.nextInt(CANDY_TYPES);
                    }
                }
            } while (findMatches().size() > 0);
            
            selectedRow = -1;
            selectedCol = -1;
            isAnimating = false;
            animations.clear();
            invalidate();
        }
        
        public void setGameListener(GameListener listener) {
            this.gameListener = listener;
        }
        
        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            cellSize = Math.min(w, h) / (float) BOARD_SIZE;
        }
        
        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            
            // Draw grid and candies
            for (int row = 0; row < BOARD_SIZE; row++) {
                for (int col = 0; col < BOARD_SIZE; col++) {
                    float left = col * cellSize;
                    float top = row * cellSize;
                    float right = left + cellSize;
                    float bottom = top + cellSize;
                    
                    RectF rect = new RectF(left + 2, top + 2, right - 2, bottom - 2);
                    
                    // Draw candy
                    int candyType = board[row][col];
                    if (candyType != EMPTY) {
                        canvas.drawRoundRect(rect, 20, 20, candyPaints[candyType]);
                        
                        // Draw candy highlight
                        Paint highlight = new Paint();
                        highlight.setColor(Color.argb(100, 255, 255, 255));
                        highlight.setStyle(Paint.Style.FILL);
                        canvas.drawCircle(left + cellSize * 0.3f, top + cellSize * 0.3f, 
                                         cellSize * 0.2f, highlight);
                    }
                    
                    // Draw grid
                    canvas.drawRect(left, top, right, bottom, gridPaint);
                    
                    // Draw selection
                    if (row == selectedRow && col == selectedCol) {
                        canvas.drawRoundRect(rect, 20, 20, selectedPaint);
                    }
                }
            }
            
            // Draw animations
            for (Animation anim : animations) {
                anim.draw(canvas);
            }
        }
        
        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (isAnimating) return true;
            
            int action = event.getAction();
            if (action == MotionEvent.ACTION_DOWN) {
                int col = (int) (event.getX() / cellSize);
                int row = (int) (event.getY() / cellSize);
                
                if (row >= 0 && row < BOARD_SIZE && col >= 0 && col < BOARD_SIZE) {
                    if (selectedRow == -1 && selectedCol == -1) {
                        // First selection
                        selectedRow = row;
                        selectedCol = col;
                    } else {
                        // Second selection - try to swap
                        if (isAdjacent(selectedRow, selectedCol, row, col)) {
                            swapAndCheck(selectedRow, selectedCol, row, col);
                        } else {
                            // Select new candy
                            selectedRow = row;
                            selectedCol = col;
                        }
                    }
                    invalidate();
                }
            }
            return true;
        }
        
        private boolean isAdjacent(int row1, int col1, int row2, int col2) {
            return (Math.abs(row1 - row2) == 1 && col1 == col2) ||
                   (Math.abs(col1 - col2) == 1 && row1 == row2);
        }
        
        private void swapAndCheck(int row1, int col1, int row2, int col2) {
            // Swap temporarily
            int temp = board[row1][col1];
            board[row1][col1] = board[row2][col2];
            board[row2][col2] = temp;
            
            // Check for matches
            Set<Point> matches = findMatches();
            
            if (matches.size() > 0) {
                // Valid move - animate swap and process matches
                animateSwap(row1, col1, row2, col2, true);
                selectedRow = -1;
                selectedCol = -1;
            } else {
                // Invalid move - swap back
                temp = board[row1][col1];
                board[row1][col1] = board[row2][col2];
                board[row2][col2] = temp;
                
                if (gameListener != null) {
                    gameListener.onInvalidMove();
                }
                selectedRow = -1;
                selectedCol = -1;
            }
        }
        
        private void animateSwap(int row1, int col1, int row2, int col2, boolean checkMatchesAfter) {
            isAnimating = true;
            
            Animation anim1 = new SwapAnimation(row1, col1, row2, col2);
            animations.add(anim1);
            
            ValueAnimator animator = ValueAnimator.ofFloat(0, 1);
            animator.setDuration(300);
            animator.setInterpolator(new OvershootInterpolator());
            animator.addUpdateListener(animation -> {
                invalidate();
            });
            animator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    animations.remove(anim1);
                    
                    // Actually swap in board array
                    int temp = board[row1][col1];
                    board[row1][col1] = board[row2][col2];
                    board[row2][col2] = temp;
                    
                    if (checkMatchesAfter) {
                        processMatches();
                    } else {
                        isAnimating = false;
                        invalidate();
                    }
                }
            });
            animator.start();
        }
        
        private Set<Point> findMatches() {
            Set<Point> matches = new HashSet<>();
            
            // Check horizontal matches
            for (int row = 0; row < BOARD_SIZE; row++) {
                for (int col = 0; col < BOARD_SIZE - 2; col++) {
                    int candy = board[row][col];
                    if (candy != EMPTY && 
                        candy == board[row][col + 1] && 
                        candy == board[row][col + 2]) {
                        
                        matches.add(new Point(row, col));
                        matches.add(new Point(row, col + 1));
                        matches.add(new Point(row, col + 2));
                        
                        // Check for longer matches
                        for (int k = col + 3; k < BOARD_SIZE; k++) {
                            if (board[row][k] == candy) {
                                matches.add(new Point(row, k));
                            } else {
                                break;
                            }
                        }
                    }
                }
            }
            
            // Check vertical matches
            for (int col = 0; col < BOARD_SIZE; col++) {
                for (int row = 0; row < BOARD_SIZE - 2; row++) {
                    int candy = board[row][col];
                    if (candy != EMPTY && 
                        candy == board[row + 1][col] && 
                        candy == board[row + 2][col]) {
                        
                        matches.add(new Point(row, col));
                        matches.add(new Point(row + 1, col));
                        matches.add(new Point(row + 2, col));
                        
                        // Check for longer matches
                        for (int k = row + 3; k < BOARD_SIZE; k++) {
                            if (board[k][col] == candy) {
                                matches.add(new Point(k, col));
                            } else {
                                break;
                            }
                        }
                    }
                }
            }
            
            return matches;
        }
        
        private void processMatches() {
            Set<Point> matches = findMatches();
            
            if (matches.size() > 0) {
                // Calculate points
                int points = matches.size() * 100;
                if (matches.size() >= 5) points *= 2;
                if (matches.size() >= 7) points *= 3;
                
                // Remove matched candies with animation
                animateRemoval(matches, points);
                
                // Drop candies
                dropCandies();
                
                // Fill empty spaces
                fillEmptySpaces();
            } else {
                isAnimating = false;
                invalidate();
            }
        }
        
        private void animateRemoval(Set<Point> matches, final int points) {
            isAnimating = true;
            
            for (Point p : matches) {
                Animation anim = new RemovalAnimation(p.x, p.y);
                animations.add(anim);
            }
            
            ValueAnimator animator = ValueAnimator.ofFloat(0, 1);
            animator.setDuration(300);
            animator.addUpdateListener(animation -> {
                invalidate();
            });
            animator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    // Remove candies from board
                    for (Point p : matches) {
                        board[p.x][p.y] = EMPTY;
                    }
                    
                    // Clear animations
                    animations.clear();
                    
                    // Notify listener
                    if (gameListener != null) {
                        gameListener.onMatch(points);
                    }
                    
                    // Check for chain reactions
                    handler.postDelayed(() -> {
                        Set<Point> newMatches = findMatches();
                        if (newMatches.size() > 0) {
                            processMatches();
                        } else {
                            isAnimating = false;
                            invalidate();
                        }
                    }, 300);
                }
            });
            animator.start();
        }
        
        private void dropCandies() {
            for (int col = 0; col < BOARD_SIZE; col++) {
                int emptyRow = BOARD_SIZE - 1;
                
                for (int row = BOARD_SIZE - 1; row >= 0; row--) {
                    if (board[row][col] != EMPTY) {
                        if (row != emptyRow) {
                            board[emptyRow][col] = board[row][col];
                            board[row][col] = EMPTY;
                            
                            // Animate drop
                            animateDrop(row, col, emptyRow, col);
                        }
                        emptyRow--;
                    }
                }
            }
        }
        
        private void animateDrop(int fromRow, int fromCol, int toRow, int toCol) {
            Animation anim = new DropAnimation(fromRow, fromCol, toRow, toCol);
            animations.add(anim);
            
            ValueAnimator animator = ValueAnimator.ofFloat(0, 1);
            animator.setDuration(300);
            animator.setInterpolator(new AccelerateInterpolator());
            animator.addUpdateListener(animation -> {
                invalidate();
            });
            animator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    animations.remove(anim);
                }
            });
            animator.start();
        }
        
        private void fillEmptySpaces() {
            for (int row = 0; row < BOARD_SIZE; row++) {
                for (int col = 0; col < BOARD_SIZE; col++) {
                    if (board[row][col] == EMPTY) {
                        board