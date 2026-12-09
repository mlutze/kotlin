/*
 * Copyright 2010-2021 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.jetbrains.kotlin.backend.jvm.mapping

import org.jetbrains.kotlin.backend.jvm.ir.isJvmInterface
import org.jetbrains.kotlin.builtins.jvm.JavaToKotlinClassMap
import org.jetbrains.kotlin.codegen.signature.JvmSignatureWriter
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrField
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.declarations.IrVariable
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.IrTypeArgument
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.types.getClass
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.fqNameWhenAvailable
import org.jetbrains.kotlin.ir.util.isKFunction
import org.jetbrains.kotlin.ir.util.isKSuspendFunction
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.render
import org.jetbrains.kotlin.load.kotlin.TypeMappingMode
import org.jetbrains.kotlin.name.SpecialNames
import org.jetbrains.kotlin.resolve.jvm.AsmTypes
import org.jetbrains.org.objectweb.asm.Type

fun IrTypeMapper.mapType(irVariable: IrVariable): Type =
    mapType(irVariable.type)

fun IrTypeMapper.mapType(irValueParameter: IrValueParameter): Type =
    mapType(irValueParameter.type)

fun IrTypeMapper.mapType(irField: IrField): Type =
    mapType(irField.type)

fun IrTypeMapper.mapSupertype(irType: IrType, sw: JvmSignatureWriter): Type =
    mapType(irType, TypeMappingMode.SUPER_TYPE, sw)

fun IrTypeMapper.mapClass(irClass: IrClass): Type =
    mapType(irClass.defaultType, TypeMappingMode.CLASS_DECLARATION)

fun IrTypeMapper.mapOwner(irClass: IrClass): Type =
    mapType(irClass.defaultType, TypeMappingMode.GENERIC_ARGUMENT)

fun IrTypeMapper.mapTypeAsDeclaration(irType: IrType): Type =
    mapType(irType, TypeMappingMode.CLASS_DECLARATION)

fun IrTypeMapper.mapTypeParameter(irType: IrType, sw: JvmSignatureWriter): Type =
    mapType(irType, TypeMappingMode.GENERIC_ARGUMENT, sw)

// TODO Matt: explain that this checks whether the erased JVM object type implements the target JVM interface (returning false conservatively when unverified) and requires InventNamesForLocalClasses to have run for local classes
fun IrTypeMapper.implementsJvmInterface(
    actualType: Type,
    erasedSourceType: IrType,
    target: Type,
): Boolean {
    if (actualType.sort != Type.OBJECT || target.sort != Type.OBJECT) return false
    if (actualType == AsmTypes.OBJECT_TYPE || target == AsmTypes.OBJECT_TYPE) return false
    val sourceClass = resolveVerifiedJvmClass(actualType, erasedSourceType) ?: return false
    if (actualType == target) return sourceClass.isJvmInterface
    return hasMatchingJvmSupertype(sourceClass, target, interfacesOnly = true)
}

// TODO Matt: explain that this checks erased JVM object-type assignability (returning false conservatively when unverified) and requires InventNamesForLocalClasses to have run for local classes
fun IrTypeMapper.isJvmClassSubtype(
    actualType: Type,
    erasedSourceType: IrType,
    target: Type,
): Boolean {
    if (actualType.sort != Type.OBJECT || target.sort != Type.OBJECT) return false
    if (target == AsmTypes.OBJECT_TYPE || actualType == target) return true
    if (actualType == AsmTypes.OBJECT_TYPE) return false
    val sourceClass = resolveVerifiedJvmClass(actualType, erasedSourceType) ?: return false
    return hasMatchingJvmSupertype(sourceClass, target, interfacesOnly = false)
}

private fun IrTypeMapper.resolveVerifiedJvmClass(actualType: Type, erasedSourceType: IrType): IrClass? {
    val sourceClass = erasedSourceType.getClass() ?: return null
    // TODO Matt: explain why KFunctionN/KSuspendFunctionN are excluded (IR supertypes include FunctionN/SuspendFunctionN, but JVM KFunction does not)
    if (sourceClass.symbol.isKFunction() || sourceClass.symbol.isKSuspendFunction()) return null
    // TODO Matt: explain why exact ASM type equality is required (guards against narrower irType than stack type per KT-39520 and multiple-bound type parameters)
    if (mapClassNonMaterialized(sourceClass) != actualType) return null
    return sourceClass
}

// TODO Matt: explain why we walk raw IrClass.superTypes instead of IrType.isSubtypeOf (needs erased JVM assignability rather than Kotlin subtyping — ignoring nullability/generics/collection mutability and matching mapped ASM types directly; avoids hot-path TypeCheckerState/substitution overhead; avoids strict IrTypeSubstitutor crashes on lowered anonymous objects, KT-43801; and unlike isSubtypeOfClass/isSubclassOf skips KFunctionN without diamond/mapNotNull overhead)
private fun IrTypeMapper.hasMatchingJvmSupertype(
    current: IrClass,
    target: Type,
    interfacesOnly: Boolean,
    visited: MutableSet<IrClass> = mutableSetOf(current),
): Boolean {
    for (superType in current.superTypes) {
        val superClass = superType.getClass() ?: continue
        if (!visited.add(superClass)) continue
        if (superClass.symbol.isKFunction() || superClass.symbol.isKSuspendFunction()) continue
        if ((!interfacesOnly || superClass.isJvmInterface) && mapClassNonMaterialized(superClass) == target) return true
        if (hasMatchingJvmSupertype(superClass, target, interfacesOnly, visited)) return true
    }
    return false
}

// TODO Matt: explain why GENERIC_ARGUMENT + materialized = false is used (boxes primitives, wraps inline classes, and avoids polluting InnerClasses attributes)
private fun IrTypeMapper.mapClassNonMaterialized(irClass: IrClass): Type =
    mapType(irClass.defaultType, TypeMappingMode.GENERIC_ARGUMENT, materialized = false)

internal fun getJvmShortName(klass: IrClass): String =
    klass.fqNameWhenAvailable?.toUnsafe()?.let { JavaToKotlinClassMap.mapKotlinToJava(it)?.shortClassName?.asString() }
        ?: SpecialNames.safeIdentifier(klass.name).identifier

internal class PossiblyInnerIrType(
    val classifier: IrClass,
    val arguments: List<IrTypeArgument>,
    private val outerType: PossiblyInnerIrType?
) {
    fun segments(): List<PossiblyInnerIrType> = outerType?.segments().orEmpty() + this
}

internal fun IrSimpleType.buildPossiblyInnerType(): PossiblyInnerIrType? =
    buildPossiblyInnerType(classOrNull?.owner, 0)

private fun IrSimpleType.buildPossiblyInnerType(classifier: IrClass?, index: Int): PossiblyInnerIrType? {
    if (classifier == null) return null

    val toIndex = classifier.typeParameters.size + index
    if (!classifier.isInner) {
        assert(toIndex == arguments.size || classifier.visibility == DescriptorVisibilities.LOCAL) {
            "${arguments.size - toIndex} trailing arguments were found in this type: ${render()}"
        }

        return PossiblyInnerIrType(classifier, arguments.subList(index, toIndex), null)
    }

    val argumentsSubList = arguments.subList(index, toIndex)
    return PossiblyInnerIrType(
        classifier, argumentsSubList,
        buildPossiblyInnerType(classifier.parentAsClass, toIndex)
    )
}
