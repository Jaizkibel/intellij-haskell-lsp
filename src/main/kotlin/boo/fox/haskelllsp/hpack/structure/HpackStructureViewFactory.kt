package boo.fox.haskelllsp.hpack.structure

import boo.fox.haskelllsp.Icons
import boo.fox.haskelllsp.hpack.psi.HpackEntry
import boo.fox.haskelllsp.hpack.psi.HpackMapping
import boo.fox.haskelllsp.hpack.psi.HpackScalar
import boo.fox.haskelllsp.hpack.psi.HpackSequence
import boo.fox.haskelllsp.hpack.psi.HpackSequenceItem
import com.intellij.ide.structureView.StructureViewBuilder
import com.intellij.ide.structureView.StructureViewModel
import com.intellij.ide.structureView.StructureViewModelBase
import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.ide.structureView.TreeBasedStructureViewBuilder
import com.intellij.ide.util.treeView.smartTree.TreeElement
import com.intellij.navigation.ItemPresentation
import com.intellij.psi.NavigatablePsiElement
import com.intellij.openapi.editor.Editor
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.lang.PsiStructureViewFactory
import javax.swing.Icon

class HpackStructureViewFactory : PsiStructureViewFactory {
    override fun getStructureViewBuilder(psiFile: PsiFile): StructureViewBuilder {
        return object : TreeBasedStructureViewBuilder() {
            override fun createStructureViewModel(editor: Editor?): StructureViewModel =
                HpackStructureViewModel(psiFile)
        }
    }
}

class HpackStructureViewModel(psiFile: PsiFile) :
    StructureViewModelBase(psiFile, HpackStructureViewElement(psiFile)) {
    override fun getSuitableClasses(): Array<Class<*>> = arrayOf(
        HpackEntry::class.java,
        HpackMapping::class.java,
        HpackSequence::class.java,
        HpackSequenceItem::class.java,
        HpackScalar::class.java,
    )
}

class HpackStructureViewElement(private val element: PsiElement) : StructureViewTreeElement {
    override fun getValue(): Any = element

    override fun navigate(requestFocus: Boolean) {
        val navigatable = element as? NavigatablePsiElement ?: return
        navigatable.navigate(requestFocus)
    }

    override fun canNavigate(): Boolean = (element as? NavigatablePsiElement)?.canNavigate() ?: true

    override fun canNavigateToSource(): Boolean = canNavigate()

    override fun getPresentation(): ItemPresentation = object : ItemPresentation {
        override fun getPresentableText(): String = presentationText()
        override fun getLocationString(): String? = locationText()
        override fun getIcon(unused: Boolean): Icon = Icons.Cabal
    }

    private fun presentationText(): String = when (element) {
        is HpackEntry -> {
            val key = element.keyName ?: "entry"
            val scalar = element.scalar
            when {
                scalar != null -> "$key: ${scalar.valueText.lineSequence().firstOrNull()?.take(60) ?: ""}"
                element.mapping != null -> "$key:"
                element.sequence != null -> "$key: [...]"
                else -> "$key:"
            }
        }
        is HpackScalar -> element.valueText.lineSequence().firstOrNull()?.take(80) ?: ""
        is HpackSequenceItem -> element.scalarValue() ?: "item"
        is HpackMapping -> "mapping"
        is HpackSequence -> "sequence"
        else -> element.text.lineSequence().firstOrNull()?.take(80) ?: "package.yaml"
    }

    private fun locationText(): String? = when (element) {
        is HpackEntry -> "key"
        is HpackScalar -> "value"
        else -> null
    }

    override fun getChildren(): Array<TreeElement> {
        val result = ArrayList<TreeElement>()
        when (element) {
            is PsiFile -> {
                element.children.filterIsInstance<HpackMapping>()
                    .flatMap { it.entries }
                    .forEach { result.add(HpackStructureViewElement(it)) }
            }
            is HpackMapping -> {
                element.children.filterIsInstance<HpackEntry>().forEach { result.add(HpackStructureViewElement(it)) }
            }
            is HpackEntry -> {
                when (val value = element.valueElement) {
                    is HpackMapping -> value.entries.forEach { result.add(HpackStructureViewElement(it)) }
                    is HpackSequence -> result.add(HpackStructureViewElement(value))
                }
            }
            is HpackSequence -> {
                element.items.forEach { result.add(HpackStructureViewElement(it)) }
            }
            is HpackSequenceItem -> {
                val value = element.valueElement
                when (value) {
                    is HpackMapping -> value.entries.forEach { result.add(HpackStructureViewElement(it)) }
                    is HpackSequence -> value.items.forEach { result.add(HpackStructureViewElement(it)) }
                }
            }
        }
        return result.toTypedArray()
    }
}
