package com.bond.chess_dashboard.game;

import org.springframework.stereotype.Service;
import org.springframework.data.domain.Pageable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.HashSet;

import org.springframework.data.domain.Page;

import com.bond.chess_dashboard.auth.dto.AuthenticatedCoach;
import com.bond.chess_dashboard.common.exception.DuplicateResourceException;
import com.bond.chess_dashboard.common.exception.InvalidPgnException;
import com.bond.chess_dashboard.common.exception.ResourceNotFoundException;
import com.bond.chess_dashboard.game.dto.CreateGameRequest;
import com.bond.chess_dashboard.game.dto.GameDetailResponse;
import com.bond.chess_dashboard.game.dto.GameSummaryResponse;
import com.bond.chess_dashboard.game.dto.ImportGamesRequest;
import com.bond.chess_dashboard.game.dto.ImportGamesResponse;
import com.bond.chess_dashboard.student.StudentService;
import com.bond.chess_dashboard.student.dto.StudentResponse;

import org.springframework.transaction.annotation.Transactional;

@Service
public class GameService {

    static final int MAX_GAMES_PER_IMPORT = 1000;

    private final GameRepository gameRepository;
    private final StudentService studentService;

    public GameService(GameRepository gameRepository, StudentService studentService) {
        this.gameRepository = gameRepository;
        this.studentService = studentService;
    }

    @Transactional
    public GameDetailResponse createGame(CreateGameRequest request, AuthenticatedCoach coach) {

        StudentResponse student = studentService.getStudentById(request.studentId(), coach);

        ParsedGame parsed = PgnParser.parse(request.pgn());

        Color color = matchColor(parsed, student);

        if (color == null && request.studentColor() == null) {
            throw new InvalidPgnException("Cannot determine student's color; specify studentColor explicitly");
        }

        color = request.studentColor() != null ? request.studentColor() : color;

        GameResult result = GameResult.from(parsed.result(), color);

        Game game = new Game(student.id(), GameSource.MANUAL, parsed.pgn(), color, result);
        game.applyMetadata(parsed);

        if (gameRepository.existsByStudentIdAndFingerprint(student.id(), game.getFingerprint())) {
            throw new DuplicateResourceException("Game already imported for this student");
        }

        return GameMapper.toDetailResponse(gameRepository.save(game));
    }

    @Transactional
    public ImportGamesResponse importGames(ImportGamesRequest request, AuthenticatedCoach coach) {
        StudentResponse student = studentService.getStudentById(request.studentId(), coach);

        List<ParsedGame> games = PgnParser.parseAll(request.pgn());

        if (games.size() > MAX_GAMES_PER_IMPORT) {
            throw new InvalidPgnException(
                    "PGN contains too many games (maximum " + MAX_GAMES_PER_IMPORT + "). "
                            + "Export a shorter date range.");
        }

        return importInto(student, games, GameSource.MANUAL);
    }

    @Transactional
    public ImportGamesResponse importFromPlatform(StudentResponse student, GameSource source, String pgn) {
        return importInto(student, PgnParser.parseAll(pgn), source);
    }

    private ImportGamesResponse importInto(StudentResponse student, List<ParsedGame> games, GameSource source) {
        
        List<Game> candidates = new ArrayList<>();
        int skippedCount = 0;
        for (ParsedGame parsed : games) {
            Color color = matchColor(parsed, student);
            if (color == null) {
                skippedCount++;
                continue;
            }

            GameResult result = GameResult.from(parsed.result(), color);
            Game game = new Game(student.id(), source, parsed.pgn(), color, result);
            game.applyMetadata(parsed);
            candidates.add(game);
        }

        Set<String> seen = new HashSet<>(candidates.isEmpty()
                ? Set.of()
                : gameRepository.findExistingFingerprints(
                        student.id(),
                        candidates.stream().map(Game::getFingerprint).toList()));

        List<Game> toSave = new ArrayList<>();
        int duplicates = 0;

        for (Game game : candidates) {
            if (seen.add(game.getFingerprint())) {
                toSave.add(game);
            } else {
                duplicates++;
            }
        }

        gameRepository.saveAll(toSave);
        return new ImportGamesResponse(toSave.size(), skippedCount, duplicates);
    }

    @Transactional(readOnly = true)
    public GameDetailResponse getGameById(Long id, AuthenticatedCoach coach) {
        Game game = findGameById(id);
        studentService.getStudentById(game.getStudentId(), coach); // throws 404 if student doesn't belong to coach
        return GameMapper.toDetailResponse(game);
    }

    @Transactional
    public void deleteGame(Long id, AuthenticatedCoach coach) {
        Game game = findGameById(id);
        studentService.getStudentById(game.getStudentId(), coach); // throws 404 if student doesn't belong to coach
        gameRepository.delete(game);
    }

    @Transactional(readOnly = true)
    public Page<GameSummaryResponse> getGamesByStudentId(Long studentId, Pageable pageable, AuthenticatedCoach coach) {
        StudentResponse student = studentService.getStudentById(studentId, coach);
        Page<Game> games = gameRepository.findByStudentId(student.id(), pageable);
        return games.map(GameMapper::toSummaryResponse);
    }

    private Game findGameById(Long id) {
        return gameRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Game", id));
    }

    private Color matchColor(ParsedGame parsed, StudentResponse student) {
        if (matches(parsed.whiteName(), student.lichessUsername())
                || matches(parsed.whiteName(), student.chessComUsername())) {
            return Color.WHITE;
        }
        if (matches(parsed.blackName(), student.lichessUsername())
                || matches(parsed.blackName(), student.chessComUsername())) {
            return Color.BLACK;
        }
        return null;
    }

    private static boolean matches(String pgnName, String username) {
        return pgnName != null && username != null && pgnName.equalsIgnoreCase(username);
    }
}
