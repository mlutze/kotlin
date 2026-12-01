/*
 * Copyright 2010-2020 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.backend.common.lower

import org.jetbrains.kotlin.backend.common.BodyLoweringPass
import org.jetbrains.kotlin.backend.common.CommonBackendContext
import org.jetbrains.kotlin.backend.common.IrElementTransformerVoidWithContext
import org.jetbrains.kotlin.backend.common.lower.loops.*
import org.jetbrains.kotlin.backend.common.lower.loops.handlers.*
import org.jetbrains.kotlin.builtins.PrimitiveType
import org.jetbrains.kotlin.builtins.UnsignedType
import org.jetbrains.kotlin.ir.IrBuiltIns
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.builders.andand
import org.jetbrains.kotlin.ir.builders.irBlock
import org.jetbrains.kotlin.ir.builders.irCall
import org.jetbrains.kotlin.ir.builders.irCallOp
import org.jetbrains.kotlin.ir.builders.irEquals
import org.jetbrains.kotlin.ir.builders.irInt
import org.jetbrains.kotlin.ir.builders.irLong
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrSymbolOwner
import org.jetbrains.kotlin.ir.declarations.IrVariable
import org.jetbrains.kotlin.ir.expressions.IrBody
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrGetValue
import org.jetbrains.kotlin.ir.expressions.IrStatementOrigin
import org.jetbrains.kotlin.ir.expressions.impl.IrCallImpl
import org.jetbrains.kotlin.ir.symbols.IrSymbol
import org.jetbrains.kotlin.ir.types.*
import org.jetbrains.kotlin.ir.util.*
import org.jetbrains.kotlin.ir.util.isNullable
import org.jetbrains.kotlin.ir.util.isSubtypeOfClass
import org.jetbrains.kotlin.ir.visitors.transformChildrenVoid
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.util.OperatorNameConventions
import org.jetbrains.kotlin.utils.addIfNotNull

/**
 * Optimizes calls to `contains` (`in` operator) for [ClosedRange]s.
 *
 * For example, the expression `X in A..B` is transformed into `A <= X && X <= B`.
 */
class RangeContainsLowering(val context: CommonBackendContext) : BodyLoweringPass {
    override fun lower(irBody: IrBody, container: IrDeclaration) {
        val transformer = Transformer(context, container as IrSymbolOwner)
        irBody.transformChildrenVoid(transformer)
    }
}

private class Transformer(
    val context: CommonBackendContext,
    val container: IrSymbolOwner
) : IrElementTransformerVoidWithContext() {
    private val headerInfoBuilder = RangeHeaderInfoBuilder(context, this::getScopeOwnerSymbol)
    fun getScopeOwnerSymbol() = currentScope?.scope?.scopeOwnerSymbol ?: container.symbol

    private fun matchClosedRangeExtensionContainsCall(expression: IrCall): Boolean {
        val callee = expression.symbol.owner
        return callee.hasShape(extensionReceiver = true, regularParameters = 1) &&
                callee.parameters[0].type.isSubtypeOfClass(context.symbols.closedRange) &&
                callee.kotlinFqName == FqName("kotlin.ranges.${OperatorNameConventions.CONTAINS}")
    }

    private fun matchIterableExtensionContainsCall(expression: IrCall): Boolean {
        val callee = expression.symbol.owner
        return callee.hasShape(extensionReceiver = true, regularParameters = 1) &&
                callee.parameters[0].type.classOrNull == context.irBuiltIns.iterableClass &&
                callee.kotlinFqName == FqName("kotlin.collections.${OperatorNameConventions.CONTAINS}")
    }

    override fun visitCall(expression: IrCall): IrExpression {
        // The call to contains() in `5 in 0..10` has origin=IN:
        //
        //   CALL 'public open fun contains (value: kotlin.Int): kotlin.Boolean [operator] declared in kotlin.ranges.IntRange' type=kotlin.Boolean origin=IN
        //
        // And when `!in` is used in `5 !in 0..10`, _both_ the not() and contains() calls have origin=NOT_IN:
        //
        //   CALL 'public final fun not (): kotlin.Boolean [operator] declared in kotlin.Boolean' type=kotlin.Boolean origin=NOT_IN
        //     $this: CALL 'public open fun contains (value: kotlin.Int): kotlin.Boolean [operator] declared in kotlin.ranges.IntRange' type=kotlin.Boolean origin=NOT_IN
        //
        // We only want to lower the call to contains(); in the `!in` case, the call to not() should be preserved.
        val origin = expression.origin
        if (origin != IrStatementOrigin.IN && origin != IrStatementOrigin.NOT_IN) {
            return super.visitCall(expression)  // The call is not an `in` expression.
        }
        if (origin == IrStatementOrigin.NOT_IN && expression.symbol == context.irBuiltIns.booleanNotSymbol) {
            return super.visitCall(expression)  // Preserve the call to not().
        }

        val hasExtensionReceiver = expression.symbol.owner.parameters.any { it.kind == IrParameterKind.ExtensionReceiver }
        val isIterableContains = hasExtensionReceiver && matchIterableExtensionContainsCall(expression)
        if (hasExtensionReceiver && !isIterableContains && !matchClosedRangeExtensionContainsCall(expression)) {
            return super.visitCall(expression)
        }

        // The HeaderInfoBuilder extracts information (e.g., lower/upper bounds, direction) from the range expression, which is the
        // receiver for the contains() call.
        val receiver = expression.arguments[0]
        val headerInfo = receiver?.accept(headerInfoBuilder, expression)
            ?: return super.visitCall(expression)  // The receiver is not a supported range (or not a range at all).

        val argument = expression.arguments[1]!!
        if (argument.type.isNullable()) {
            // There are stdlib extension functions that return false for null arguments, e.g., IntRange.contains(Int?). We currently
            // do not optimize such calls.
            return super.visitCall(expression)
        }
        if (isIterableContains &&
            (headerInfo !is ProgressionHeaderInfo || argument.type.classOrNull != headerInfo.progressionType.elementClass.symbol)
        ) {
            return super.visitCall(expression)
        }

        val builder = context.createIrBuilder(getScopeOwnerSymbol(), expression.startOffset, expression.endOffset)
        return builder.buildContainsComparison(headerInfo, argument, origin) ?: super.visitCall(expression)  // The call cannot be lowered.
    }

    private fun DeclarationIrBuilder.buildContainsComparison(
        headerInfo: HeaderInfo,
        argument: IrExpression,
        origin: IrStatementOrigin
    ): IrExpression? {
        // If the lower bound of the range is A, the upper bound is B, and the argument is X, the contains() call is generally transformed
        // into `A <= X && X <= B`. However, when any of these expressions (A/B/X) can have side-effects, they must resolve in the order
        // in the expression. E.g., for `X in A..B` the order is A -> B -> X (the equivalent call is `(A..B).contains(X)`), and for
        // `X in B downTo A` the order is B -> A -> X (the equivalent call is `(B.downTo(A)).contains(X)`).
        // Therefore, we need to know in which order the expressions appear in the contains() expression. `shouldUpperComeFirst` is true
        // when the expression or variable for `B` (upper) should appear in the lowered IR before `A` (lower).

        val lower: IrExpression
        val upper: IrExpression
        val isLowerInclusive: Boolean
        val isUpperInclusive: Boolean
        val shouldUpperComeFirst: Boolean
        val useCompareTo: Boolean
        val isNumericRange: Boolean
        var progressionType: ProgressionType? = null
        var positiveStep: IrExpression? = null
        var isIncreasing = true
        val additionalStatements = mutableListOf<IrStatement>()

        when (headerInfo) {
            is NumericHeaderInfo -> {
                when (headerInfo) {
                    is ProgressionHeaderInfo -> {
                        additionalStatements.addAll(headerInfo.additionalStatements)
                    }
                    // None of the handlers in RangeHeaderInfoBuilder should return a IndexedGetHeaderInfo (those are only for loops).
                    is IndexedGetHeaderInfo -> error("Unexpected IndexedGetHeaderInfo returned by RangeHeaderInfoBuilder")
                }

                progressionType = headerInfo.progressionType
                val stepClass = headerInfo.progressionType.stepClass
                val isLongStep = stepClass.symbol == context.irBuiltIns.longClass

                when (headerInfo.direction) {
                    ProgressionDirection.INCREASING -> {
                        val resolvedStep = resolvePositiveStep(headerInfo.step, stepClass, isLongStep, negate = false)
                        if (!resolvedStep.isValid) return null
                        positiveStep = resolvedStep.nonUnitStep

                        // There are 2 cases for an optimizable range with INCREASING direction:
                        //   1. `X in A..B`:
                        //      Produces HeaderInfo with first = A, last = B, isReversed = false (`first/A` is lower).
                        //      Expression for `lower/A` should come first.
                        //   2. `X in (B downTo A).reversed()`:
                        //      Produces HeaderInfo with first = A, last = B, isReversed = true (`first/A` is lower).
                        //      Expression for `upper/B` should come first.
                        lower = headerInfo.first
                        upper = headerInfo.last
                        isLowerInclusive = true
                        isUpperInclusive = headerInfo.isLastInclusive
                        shouldUpperComeFirst = headerInfo.isReversed
                        isIncreasing = true
                    }
                    ProgressionDirection.DECREASING -> {
                        val resolvedStep = resolvePositiveStep(headerInfo.step, stepClass, isLongStep, negate = true)
                        if (!resolvedStep.isValid) return null
                        positiveStep = resolvedStep.nonUnitStep

                        // There are 2 cases for an optimizable range with DECREASING direction:
                        //   1. `X in B downTo A`:
                        //      Produces HeaderInfo with first = B, last = A, isReversed = false (`last/A` is lower).
                        //      Expression for `upper/B` should come first.
                        //   2. `X in (A..B).reversed()`:
                        //      Produces HeaderInfo with first = B, last = A, isReversed = true (`last/A` is lower).
                        //      Expression for `lower/A` should come first.
                        lower = headerInfo.last
                        upper = headerInfo.first
                        isLowerInclusive = headerInfo.isLastInclusive
                        isUpperInclusive = true
                        shouldUpperComeFirst = !headerInfo.isReversed
                        isIncreasing = false
                    }
                    ProgressionDirection.UNKNOWN -> return null
                }

                // `compareTo` must be used for UInt/ULong; they don't have intrinsic comparison operators.
                useCompareTo = headerInfo.progressionType is UnsignedProgressionType
                isNumericRange = true
            }
            is FloatingPointRangeHeaderInfo -> {
                lower = headerInfo.start
                upper = headerInfo.endInclusive
                isLowerInclusive = true
                isUpperInclusive = true
                shouldUpperComeFirst = false
                useCompareTo = false
                isNumericRange = true
            }
            is ComparableRangeInfo -> {
                lower = headerInfo.start
                upper = headerInfo.endInclusive
                isLowerInclusive = true
                isUpperInclusive = true
                shouldUpperComeFirst = false
                useCompareTo = true
                isNumericRange = false
            }
            else -> return null
        }

        // The transformed expression is `A <= X && X <= B`. If the argument expression X can have side effects, it must be stored in a
        // temp variable before the expression so it does not get evaluated twice. If A and/or B can have side effects, they must also be
        // stored in temp variables BEFORE X.
        //
        // On the other hand, if X can NOT have side effects, it does NOT need to be stored in a temp variable. However, because of
        // short-circuit evaluation of &&, if A and/or B can have side effects, we need to make sure they get evaluated regardless.
        // We accomplish this be storing it in a temp variable (the alternative is to duplicate A/B in a block in the "else" branch before
        // returning false). We can also switch the order of the clauses to ensure evaluation. See below for the expected outcomes:
        //
        //   =======|=======|=======|======================|================|=======================
        //   Can have side effects? | (Note B is "upper")  |                |
        //      X   |   A   |   B   | shouldUpperComeFirst | Temp var order | Transformed expression
        //   =======|=======|=======|======================|================|=======================
        //    True  | True  | True  | False                | A -> B -> X    | A <= X && X <= B *
        //    True  | True  | True  | True                 | B -> A -> X    | A <= X && X <= B *
        //    True  | True  | False | False/True           | A -> X         | A <= X && X <= B *
        //    True  | False | True  | False/True           | B -> X         | A <= X && X <= B *
        //    True  | False | False | False/True           | X              | A <= X && X <= B *
        //   -------|-------|-------|----------------------|----------------|-----------------------
        //    False | True  | True  | False                | A **           | X <= B && A <= X ***
        //    False | True  | True  | True                 | B **           | A <= X && X <= B ***
        //    False | True  | False | False/True           | [None]         | A <= X && X <= B ***
        //    False | False | True  | False/True           | [None]         | X <= B && A <= X ***
        //    False | False | False | False/True           | [None]         | A <= X && X <= B *
        //   =======|=======|=======|======================|================|=======================
        //
        // *   - Order does not matter.
        // **  - Bound with side effect is stored in a temp variable to ensure evaluation even if right side is short-circuited.
        // *** - Bound with side effect is on left side of && to make sure it always gets evaluated.

        var arg = argument
        val builtIns = context.irBuiltIns
        val comparisonClass = if (isNumericRange) {
            computeComparisonClass(this@Transformer.context.irBuiltIns, lower.type, upper.type, arg.type) ?: return null
        } else {
            assert(headerInfo is ComparableRangeInfo)
            this@Transformer.context.irBuiltIns.comparableClass.owner
        }

        if (isNumericRange) {
            // Convert argument to the "widest" common numeric type for comparisons.
            // Note that we do the same for the bounds below. If it is necessary to convert the argument, it's better to do it once and
            // store in a temp variable, since it is used twice in the transformed expression (bounds are only used once).
            arg = arg.castIfNecessary(comparisonClass)
        }

        val lowerType = lower.type
        val upperType = upper.type
        val lowerConst = lower.constLongValue
        val upperConst = upper.constLongValue

        val [argVar, argExpression] = createTemporaryVariableIfNecessary(arg, "containsArg")
        var lowerExpression: IrExpression
        var upperExpression: IrExpression
        val useLowerClauseOnLeftSide: Boolean
        if (argVar != null) {
            val lowerToCache = if (positiveStep != null && isIncreasing) lower.castIfNecessary(comparisonClass) else lower
            val upperToCache = if (positiveStep != null && !isIncreasing) upper.castIfNecessary(comparisonClass) else upper
            val [lowerVar, tmpLowerExpression] = createTemporaryVariableIfNecessary(lowerToCache, "containsLower")
            val [upperVar, tmpUpperExpression] = createTemporaryVariableIfNecessary(upperToCache, "containsUpper")
            if (shouldUpperComeFirst) {
                additionalStatements.addIfNotNull(upperVar)
                additionalStatements.addIfNotNull(lowerVar)
            } else {
                additionalStatements.addIfNotNull(lowerVar)
                additionalStatements.addIfNotNull(upperVar)
            }
            lowerExpression = tmpLowerExpression.shallowCopy()
            upperExpression = tmpUpperExpression.shallowCopy()
            useLowerClauseOnLeftSide = true
        } else if (positiveStep != null) {
            val lowerToCache = if (isIncreasing) lower.castIfNecessary(comparisonClass) else lower
            val upperToCache = if (!isIncreasing) upper.castIfNecessary(comparisonClass) else upper
            val bothHaveSideEffects = lowerToCache.canHaveSideEffects && upperToCache.canHaveSideEffects
            if (shouldUpperComeFirst) {
                val [upperVar, tmpUpperExpression] = if (!isIncreasing || bothHaveSideEffects) {
                    createTemporaryVariableIfNecessary(upperToCache, "containsUpper")
                } else {
                    Pair(null, upperToCache)
                }
                val [lowerVar, tmpLowerExpression] = if (isIncreasing) {
                    createTemporaryVariableIfNecessary(lowerToCache, "containsLower")
                } else {
                    Pair(null, lowerToCache)
                }
                additionalStatements.addIfNotNull(upperVar)
                additionalStatements.addIfNotNull(lowerVar)
                lowerExpression = tmpLowerExpression
                upperExpression = tmpUpperExpression
            } else {
                val [lowerVar, tmpLowerExpression] = if (isIncreasing || bothHaveSideEffects) {
                    createTemporaryVariableIfNecessary(lowerToCache, "containsLower")
                } else {
                    Pair(null, lowerToCache)
                }
                val [upperVar, tmpUpperExpression] = if (!isIncreasing) {
                    createTemporaryVariableIfNecessary(upperToCache, "containsUpper")
                } else {
                    Pair(null, upperToCache)
                }
                additionalStatements.addIfNotNull(lowerVar)
                additionalStatements.addIfNotNull(upperVar)
                lowerExpression = tmpLowerExpression
                upperExpression = tmpUpperExpression
            }
            useLowerClauseOnLeftSide = !upperExpression.canHaveSideEffects
        } else if (lower.canHaveSideEffects && upper.canHaveSideEffects) {
            if (shouldUpperComeFirst) {
                val [upperVar, tmpUpperExpression] = createTemporaryVariableIfNecessary(upper, "containsUpper")
                additionalStatements.add(upperVar!!)
                lowerExpression = lower
                upperExpression = tmpUpperExpression.shallowCopy()
                useLowerClauseOnLeftSide = true
            } else {
                val [lowerVar, tmpLowerExpression] = createTemporaryVariableIfNecessary(lower, "containsLower")
                additionalStatements.add(lowerVar!!)
                lowerExpression = tmpLowerExpression.shallowCopy()
                upperExpression = upper
                useLowerClauseOnLeftSide = false
            }
        } else {
            lowerExpression = lower
            upperExpression = upper
            useLowerClauseOnLeftSide = !upper.canHaveSideEffects
        }
        additionalStatements.addIfNotNull(argVar)

        if (isNumericRange) {
            lowerExpression = lowerExpression.castIfNecessary(comparisonClass)
            upperExpression = upperExpression.castIfNecessary(comparisonClass)
        }

        val lowerCompFun = if (isLowerInclusive) {
            builtIns.lessOrEqualFunByOperandType
        } else {
            builtIns.lessFunByOperandType
        }.getValue(if (useCompareTo) builtIns.intClass else comparisonClass.symbol)
        val upperCompFun = if (isUpperInclusive) {
            builtIns.lessOrEqualFunByOperandType
        } else {
            builtIns.lessFunByOperandType
        }.getValue(if (useCompareTo) builtIns.intClass else comparisonClass.symbol)
        val compareToFun = comparisonClass.functions.singleOrNull {
            it.name == OperatorNameConventions.COMPARE_TO &&
                    it.hasShape(dispatchReceiver = true, regularParameters = 1) &&
                    (!isNumericRange || it.parameters[1].type == comparisonClass.defaultType)
        } ?: return null

        val lowerBoundArg = if (positiveStep != null && isIncreasing) lowerExpression.shallowCopy() else lowerExpression
        val upperBoundArg = if (positiveStep != null && !isIncreasing) upperExpression.shallowCopy() else upperExpression

        // contains() function for ComparableRange is implemented as `value >= start && value <= endInclusive` (`value` is the argument).
        // Therefore the dispatch receiver for the compareTo() calls should be the argument. This is important since the implementation
        // for compareTo() may have side effects dependent on which expressions are the receiver and argument
        // (see evaluationOrderForComparableRange.kt test).
        val lowerClause = if (useCompareTo) {
            irCall(lowerCompFun).apply {
                arguments[0] = irInt(0)
                arguments[1] = irCall(compareToFun).apply {
                    arguments[0] = argExpression.shallowCopy()
                    arguments[1] = lowerBoundArg
                }
            }
        } else {
            irCall(lowerCompFun).apply {
                arguments[0] = lowerBoundArg
                arguments[1] = argExpression.shallowCopy()
            }
        }
        val upperClause = if (useCompareTo) {
            irCall(upperCompFun).apply {
                arguments[0] = irCall(compareToFun).apply {
                    arguments[0] = argExpression.shallowCopy()
                    arguments[1] = upperBoundArg
                }
                arguments[1] = irInt(0)
            }
        } else {
            irCall(upperCompFun).apply {
                arguments[0] = argExpression.shallowCopy()
                arguments[1] = upperBoundArg
            }
        }

        val boundsCheck = context.andand(
            if (useLowerClauseOnLeftSide) lowerClause else upperClause,
            if (useLowerClauseOnLeftSide) upperClause else lowerClause,
            origin
        )
        val contains = if (positiveStep != null) {
            val firstExpression = (if (isIncreasing) lowerExpression else upperExpression).shallowCopy()
            val nonOverflowingSignedDiff = isNonOverflowingSignedDiff(
                progressionType!!,
                lowerType,
                upperType,
                lowerConst,
                upperConst,
                isLowerInclusive,
                isUpperInclusive,
            )
            val stepClause = buildStepClause(
                progressionType,
                comparisonClass,
                argExpression.shallowCopy(),
                firstExpression,
                positiveStep,
                isIncreasing,
                nonOverflowingSignedDiff,
            ) ?: return null
            context.andand(boundsCheck, stepClause, origin)
        } else {
            boundsCheck
        }
        return if (additionalStatements.isEmpty()) {
            contains
        } else {
            irBlock {
                for (stmt in additionalStatements) {
                    +stmt
                }
                +contains
            }
        }
    }

    private fun computeComparisonClass(
        irBuiltIns: IrBuiltIns,
        lowerType: IrType,
        upperType: IrType,
        argumentType: IrType
    ): IrClass? {
        val commonBoundType = leastCommonPrimitiveNumericType(irBuiltIns, lowerType, upperType) ?: return null
        return leastCommonPrimitiveNumericType(irBuiltIns, argumentType, commonBoundType)?.getClass()
    }

    private fun leastCommonPrimitiveNumericType(irBuiltIns: IrBuiltIns, type1: IrType, type2: IrType): IrType? {
        // In case of type parameters, use their upper bounds instead
        val t1 = (type1 as IrSimpleType).classifier.closestSuperClass()!!.defaultType
        val t2 = (type2 as IrSimpleType).classifier.closestSuperClass()!!.defaultType
        val primitive1 = t1.getPrimitiveType()
        val primitive2 = t2.getPrimitiveType()
        val unsigned1 = t1.getUnsignedType()
        val unsigned2 = t2.getUnsignedType()

        return when {
            primitive1 == PrimitiveType.DOUBLE || primitive2 == PrimitiveType.DOUBLE -> irBuiltIns.doubleClass
            primitive1 == PrimitiveType.FLOAT || primitive2 == PrimitiveType.FLOAT -> irBuiltIns.floatClass
            unsigned1 == UnsignedType.ULONG || unsigned2 == UnsignedType.ULONG -> irBuiltIns.ulongClass!!
            unsigned1.isPromotableToUInt() || unsigned2.isPromotableToUInt() -> irBuiltIns.uintClass!!
            primitive1 == PrimitiveType.LONG || primitive2 == PrimitiveType.LONG -> irBuiltIns.longClass
            primitive1.isPromotableToInt() || primitive2.isPromotableToInt() -> irBuiltIns.intClass
            primitive1 == PrimitiveType.CHAR || primitive2 == PrimitiveType.CHAR -> irBuiltIns.charClass
            else -> error("Unexpected types: t1=${t1.render()}, t2=${t2.render()}")
        }.defaultType
    }

    private fun PrimitiveType?.isPromotableToInt(): Boolean =
        this == PrimitiveType.INT || this == PrimitiveType.SHORT || this == PrimitiveType.BYTE

    private fun UnsignedType?.isPromotableToUInt(): Boolean =
        this == UnsignedType.UINT || this == UnsignedType.USHORT || this == UnsignedType.UBYTE

    private class ResolvedStep(val isValid: Boolean, val nonUnitStep: IrExpression?)

    private fun DeclarationIrBuilder.resolvePositiveStep(
        step: IrExpression,
        stepClass: IrClass,
        isLongStep: Boolean,
        negate: Boolean,
    ): ResolvedStep {
        var current = step
        var shouldNegate = negate
        while (current is IrCall &&
            current.symbol.owner.name == OperatorNameConventions.UNARY_MINUS &&
            current.symbol.owner.hasShape(dispatchReceiver = true)
        ) {
            current = current.dispatchReceiver!!
            shouldNegate = !shouldNegate
        }

        val constVal = current.constLongValueOrImmutableVar()
        if (constVal != null) {
            val minStepValue = if (isLongStep) Long.MIN_VALUE else Int.MIN_VALUE.toLong()
            if (shouldNegate && constVal == minStepValue) return ResolvedStep(isValid = false, nonUnitStep = null)
            val positiveConst = if (shouldNegate) -constVal else constVal
            if (positiveConst <= 0L) return ResolvedStep(isValid = false, nonUnitStep = null)
            if (positiveConst == 1L) return ResolvedStep(isValid = true, nonUnitStep = null)
            val constExpr = if (isLongStep) irLong(positiveConst) else irInt(positiveConst.toInt())
            return ResolvedStep(isValid = true, nonUnitStep = constExpr)
        }

        val expr = if (shouldNegate) current.shallowCopy().negate() else current.shallowCopy()
        return ResolvedStep(isValid = true, nonUnitStep = expr.castIfNecessary(stepClass))
    }

    private fun IrExpression.constLongValueOrImmutableVar(): Long? =
        constLongValue ?: ((this as? IrGetValue)?.symbol?.owner as? IrVariable)
            ?.takeIf { !it.isVar }
            ?.initializer
            ?.constLongValue

    private fun isNonOverflowingSignedDiff(
        progressionType: ProgressionType,
        lowerType: IrType,
        upperType: IrType,
        lowerConst: Long?,
        upperConst: Long?,
        isLowerInclusive: Boolean,
        isUpperInclusive: Boolean,
    ): Boolean {
        if (progressionType is UnsignedProgressionType) return false
        if ((lowerType.isByte() || lowerType.isShort()) && (upperType.isByte() || upperType.isShort())) return true
        if (lowerConst != null && (lowerConst >= 0L || (!isLowerInclusive && lowerConst == -1L))) return true
        if (upperConst != null && (upperConst < 0L || (!isUpperInclusive && upperConst == 0L))) return true
        return false
    }

    private fun IrExpression.toSignedStepType(stepClass: IrClass): IrExpression {
        val sourceType = type
        val targetType = stepClass.defaultType
        if (sourceType == targetType) return this
        if (this is IrConst) return castIfNecessary(stepClass)
        val unsafeCoerce = context.symbols.unsafeCoerceIntrinsic
        return if (unsafeCoerce != null) {
            IrCallImpl(
                startOffset, endOffset, targetType,
                unsafeCoerce,
                typeArgumentsCount = 2
            ).apply {
                typeArguments[0] = sourceType
                typeArguments[1] = targetType
                arguments[0] = this@toSignedStepType
            }
        } else {
            castIfNecessary(stepClass)
        }
    }

    private fun DeclarationIrBuilder.buildStepClause(
        progressionType: ProgressionType,
        comparisonClass: IrClass,
        argExpression: IrExpression,
        firstExpression: IrExpression,
        positiveStep: IrExpression,
        isIncreasing: Boolean,
        isNonOverflowingSignedDiff: Boolean,
    ): IrExpression? {
        val builtIns = this@Transformer.context.irBuiltIns
        val symbols = this@Transformer.context.symbols
        val stepClass = progressionType.stepClass
        val isLongStep = stepClass.symbol == builtIns.longClass

        val diff = if (comparisonClass.symbol == builtIns.charClass) {
            val minusFun = builtIns.charClass.owner.functions.single {
                it.name == OperatorNameConventions.MINUS &&
                        it.hasShape(dispatchReceiver = true, regularParameters = 1, parameterTypes = listOf(null, builtIns.charType))
            }
            val lhs = if (isIncreasing) argExpression else firstExpression
            val rhs = if (isIncreasing) firstExpression else argExpression
            irCallOp(minusFun.symbol, minusFun.returnType, lhs, rhs)
        } else {
            val argSigned = argExpression.toSignedStepType(stepClass)
            val firstSigned = firstExpression.toSignedStepType(stepClass)
            if (isIncreasing && firstSigned.constLongValue == 0L) {
                argSigned
            } else {
                val minusFun = stepClass.functions.single {
                    it.name == OperatorNameConventions.MINUS &&
                            it.hasShape(dispatchReceiver = true, regularParameters = 1, parameterTypes = listOf(null, stepClass.defaultType))
                }
                val lhs = if (isIncreasing) argSigned else firstSigned
                val rhs = if (isIncreasing) firstSigned else argSigned
                irCallOp(minusFun.symbol, minusFun.returnType, lhs, rhs)
            }
        }

        val zeroStep = if (isLongStep) irLong(0L) else irInt(0)
        val positiveStepConst = positiveStep.constLongValue
        if (positiveStepConst != null && (positiveStepConst and (positiveStepConst - 1L)) == 0L) {
            val andFun = stepClass.functions.single {
                it.name == OperatorNameConventions.AND &&
                        it.hasShape(dispatchReceiver = true, regularParameters = 1, parameterTypes = listOf(null, stepClass.defaultType))
            }
            val mask = if (isLongStep) irLong(positiveStepConst - 1L) else irInt((positiveStepConst - 1L).toInt())
            return irEquals(irCallOp(andFun.symbol, andFun.returnType, diff, mask), zeroStep)
        }

        if (comparisonClass.symbol == builtIns.charClass || isNonOverflowingSignedDiff) {
            val remFun = stepClass.functions.single {
                it.name == OperatorNameConventions.REM &&
                        it.hasShape(dispatchReceiver = true, regularParameters = 1, parameterTypes = listOf(null, stepClass.defaultType))
            }
            return irEquals(irCallOp(remFun.symbol, remFun.returnType, diff, positiveStep), zeroStep)
        }

        val remainderUnsignedFun = symbols.remainderUnsignedByType[stepClass.symbol]
        if (remainderUnsignedFun != null) {
            val remCall = irCall(remainderUnsignedFun).apply {
                arguments[0] = diff
                arguments[1] = positiveStep
            }
            return irEquals(remCall, zeroStep)
        }

        val unsignedRemFun = if (isLongStep) symbols.ulongRemainderFunction else symbols.uintRemainderFunction
        if (unsignedRemFun != null) {
            val toUnsignedFun = if (isLongStep) {
                symbols.toULongByExtensionReceiver.getValue(builtIns.longClass)
            } else {
                symbols.toUIntByExtensionReceiver.getValue(builtIns.intClass)
            }
            val diffUnsigned = irCall(toUnsignedFun).apply { arguments[0] = diff }
            val stepUnsigned = irCall(toUnsignedFun).apply { arguments[0] = positiveStep }
            val remCall = irCall(unsignedRemFun).apply {
                arguments[0] = diffUnsigned
                arguments[1] = stepUnsigned
            }
            return irEquals(remCall.toSignedStepType(stepClass), zeroStep)
        }

        return null
    }
}

internal open class RangeHeaderInfoBuilder(context: CommonBackendContext, scopeOwnerSymbol: () -> IrSymbol) :
    HeaderInfoBuilder(context, scopeOwnerSymbol, allowUnsignedBounds = true) {

    override val progressionHandlers = listOf(
        CollectionIndicesHandler(context),
        ArrayIndicesHandler(context),
        CharSequenceIndicesHandler(context),
        UntilHandler(context),
        RangeUntilHandler(context),
        DownToHandler(context),
        RangeToHandler(context),
        StepHandler(context, this, recalculateTopLevelLast = false),
    )

    override val callHandlers = listOf(
        FloatingPointRangeToHandler,
        ComparableRangeToHandler(context),
        ReversedHandler(context, this)
    )

    override val expressionHandlers = listOf(DefaultProgressionHandler(context, allowUnsignedBounds = true))
}

/** Builds a [HeaderInfo] for closed floating-point ranges built using the `rangeTo` function. */
internal object FloatingPointRangeToHandler : HeaderInfoHandler<IrCall, Nothing?> {
    override fun matchIterable(expression: IrCall): Boolean {
        val callee = expression.symbol.owner
        return callee.hasShape(extensionReceiver = true, regularParameters = 1) &&
                callee.parameters[0].let { it.type.isFloat() || it.type.isDouble() } &&
                callee.parameters[1].let { it.type.isFloat() || it.type.isDouble() } &&
                callee.kotlinFqName == FqName("kotlin.ranges.${OperatorNameConventions.RANGE_TO}")
    }

    override fun build(expression: IrCall, data: Nothing?, scopeOwner: IrSymbol) =
        FloatingPointRangeHeaderInfo(
            start = expression.arguments[0]!!,
            endInclusive = expression.arguments[1]!!
        )
}

/** Builds a [HeaderInfo] for ranges of Comparables built using the `rangeTo` extension function. */
internal class ComparableRangeToHandler(private val context: CommonBackendContext) : HeaderInfoHandler<IrCall, Nothing?> {
    override fun matchIterable(expression: IrCall): Boolean {
        val callee = expression.symbol.owner
        return callee.hasShape(extensionReceiver = true, regularParameters = 1) &&
                callee.parameters[0].type.isSubtypeOfClass(context.irBuiltIns.comparableClass) &&
                callee.kotlinFqName == FqName("kotlin.ranges.${OperatorNameConventions.RANGE_TO}")
    }

    override fun build(expression: IrCall, data: Nothing?, scopeOwner: IrSymbol) =
        ComparableRangeInfo(
            start = expression.arguments[0]!!,
            endInclusive = expression.arguments[1]!!
        )
}
