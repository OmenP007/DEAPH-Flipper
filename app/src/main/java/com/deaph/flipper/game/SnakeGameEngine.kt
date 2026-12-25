package com.deaph.flipper.game

import kotlin.random.Random

enum class SnakeDir { UP, DOWN, LEFT, RIGHT }

data class GridPt(val x: Int, val y: Int)

data class SnakeGameState(
    val width: Int = 28,
    val height: Int = 12,
    val snake: List<GridPt> = listOf(GridPt(14, 6), GridPt(13, 6), GridPt(12, 6)),
    val dir: SnakeDir = SnakeDir.RIGHT,
    val food: GridPt = GridPt(20, 6),
    val score: Int = 0,
    val highScore: Int = 0,
    val gameOver: Boolean = false
)

object SnakeGameEngine {

    fun changeDirection(state: SnakeGameState, next: SnakeDir): SnakeGameState {
        if (state.gameOver) return state
        val opposite = when (state.dir) {
            SnakeDir.UP -> SnakeDir.DOWN
            SnakeDir.DOWN -> SnakeDir.UP
            SnakeDir.LEFT -> SnakeDir.RIGHT
            SnakeDir.RIGHT -> SnakeDir.LEFT
        }
        return if (next == opposite) state else state.copy(dir = next)
    }

    fun step(state: SnakeGameState, random: Random = Random.Default): SnakeGameState {
        if (state.gameOver) return state
        val head = state.snake.first()
        val next = when (state.dir) {
            SnakeDir.UP -> GridPt(head.x, head.y - 1)
            SnakeDir.DOWN -> GridPt(head.x, head.y + 1)
            SnakeDir.LEFT -> GridPt(head.x - 1, head.y)
            SnakeDir.RIGHT -> GridPt(head.x + 1, head.y)
        }

        if (next.x !in 0 until state.width || next.y !in 0 until state.height || next in state.snake) {
            return state.copy(gameOver = true, highScore = maxOf(state.highScore, state.score))
        }

        val ate = next == state.food
        val newSnake = if (ate) {
            listOf(next) + state.snake
        } else {
            listOf(next) + state.snake.dropLast(1)
        }
        val newScore = if (ate) state.score + 1 else state.score
        val newFood = if (ate) spawnFood(state.width, state.height, newSnake, random) else state.food

        return state.copy(
            snake = newSnake,
            food = newFood,
            score = newScore,
            highScore = maxOf(state.highScore, newScore)
        )
    }

    fun reset(highScore: Int): SnakeGameState = SnakeGameState(highScore = highScore)

    private fun spawnFood(w: Int, h: Int, snake: List<GridPt>, random: Random): GridPt {
        val occupied = snake.toSet()
        for (i in 0..200) {
            val pt = GridPt(random.nextInt(w), random.nextInt(h))
            if (pt !in occupied) return pt
        }
        for (y in 0 until h) {
            for (x in 0 until w) {
                val pt = GridPt(x, y)
                if (pt !in occupied) return pt
            }
        }
        return GridPt(0, 0)
    }
}
