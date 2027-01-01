package com.jestk.browser.domain.model

/**
 * How much the interface moves: [REDUCED] replaces movement with short fades and switches dock tabs at
 * once, [OFF] also drops the fades. Motion that follows a finger stays in every mode.
 */
enum class MotionMode { NORMAL, REDUCED, OFF }
