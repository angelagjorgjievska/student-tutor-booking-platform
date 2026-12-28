import { useState } from 'react'
import { getMaterialFile } from '../api/lessonMaterialApi.js'

function useMaterialDownload() {
    const [downloadingMaterialId, setDownloadingMaterialId] = useState(null)
    const [downloadError, setDownloadError] = useState('')

    async function handleDownloadMaterial(material) {
        if (downloadingMaterialId !== null) return

        setDownloadError('')
        setDownloadingMaterialId(material.id)

        try {
            const file = await getMaterialFile(material.id)

            const objectUrl = URL.createObjectURL(file)

            const link = document.createElement('a')
            link.href = objectUrl
            link.download = material.originalFileName || 'lesson-material'

            document.body.appendChild(link)
            link.click()
            link.remove()

            window.setTimeout(() => {
                URL.revokeObjectURL(objectUrl)
            }, 1000)
        } catch (error) {
            setDownloadError(
                error.message || 'Unable to download this file.'
            )
        } finally {
            setDownloadingMaterialId(null)
        }
    }

    return {
        downloadingMaterialId,
        downloadError,
        handleDownloadMaterial,
    }
}

export default useMaterialDownload