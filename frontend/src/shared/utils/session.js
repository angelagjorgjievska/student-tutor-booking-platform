export const SESSION_UPDATED_EVENT = 'tutorflow-session-updated'

export function getSession() {
    try {
        const session = JSON.parse(
            sessionStorage.getItem('tutorflow-session')
        )

        return session?.token && session?.user
            ? session
            : null
    } catch {
        return null
    }
}

export function updateSessionUser(changes) {
    const session = getSession()

    if (!session) return

    const updatedSession = {
        ...session,
        user: {
            ...session.user,
            ...changes,
        },
    }

    sessionStorage.setItem(
        'tutorflow-session',
        JSON.stringify(updatedSession)
    )

    window.dispatchEvent(new Event(SESSION_UPDATED_EVENT))
}