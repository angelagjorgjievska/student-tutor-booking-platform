import { useEffect, useState } from 'react'
import {disconnectGoogleMeetConnection, getGoogleMeetConnectionStatus, startGoogleMeetConnection,} from '../api/googleMeetApi.js'
import BookingDialog from '../../../shared/components/BookingDialog.jsx'
import { useSearchParams } from 'react-router-dom'
import { Video } from 'lucide-react'

function GoogleMeetSettingsCard({ token }) {
    const [connected, setConnected] = useState(null)
    const [reconnectRequired, setReconnectRequired] = useState(false)
    const [googleEmail, setGoogleEmail] = useState(null)
    const [statusError, setStatusError] = useState('')
    const [connectError, setConnectError] = useState('')
    const [isConnecting, setIsConnecting] = useState(false)
    const [isDisconnecting, setIsDisconnecting] = useState(false)
    const [disconnectError, setDisconnectError] = useState('')
    const [isDisconnectDialogOpen, setIsDisconnectDialogOpen] = useState(false)
    const [searchParams, setSearchParams] = useSearchParams()
    const [isChangeDialogOpen, setIsChangeDialogOpen] = useState(false)

    const wasGoogleConnectionCancelled = searchParams.get('googleConnection') === 'cancelled'

    const isMeetScopeMissing = searchParams.get('googleConnection') === 'missingMeetScope'
    const needsReconnect = reconnectRequired || (connected === true && !googleEmail)

    useEffect(() => {
        const controller = new AbortController()

        async function loadConnectionStatus() {
            try {
                const data = await getGoogleMeetConnectionStatus(
                    token,
                    controller.signal
                )

                if (controller.signal.aborted) return

                setConnected(data.connected)
                setReconnectRequired(data.reconnectRequired === true)
                setGoogleEmail(data.googleEmail ?? null)
            } catch (error) {
                if (controller.signal.aborted) return

                setStatusError(
                    error.message || 'Unable to check your Google account connection.'
                )
            }
        }

        void loadConnectionStatus()

        return () => controller.abort()
    }, [token])

    async function handleConnect() {
        if (isConnecting) return

        setConnectError('')
        setIsConnecting(true)

        try {
            const { authorizationUrl } = await startGoogleMeetConnection(token)
            window.location.assign(authorizationUrl)
        } catch (error) {
            setConnectError(
                error.message || 'Unable to start Google account connection.'
            )
            setIsConnecting(false)
        }
    }

    async function handleDisconnect() {
        if (isDisconnecting || isConnecting) return

        setDisconnectError('')
        setIsDisconnecting(true)

        try {
            await disconnectGoogleMeetConnection(token)
            setIsDisconnectDialogOpen(false)
            setConnected(false)
            setReconnectRequired(false)
            setGoogleEmail(null)
            setConnectError('')
        } catch (error) {
            setDisconnectError(
                error.message || 'Unable to disconnect your Google account.'
            )
        } finally {
            setIsDisconnecting(false)
        }
    }

    return (
        <section
            className="settings-card settings-google-meet"
            aria-labelledby="google-meet-title"
        >
            <div className="google-meet-heading">
                <span className="google-meet-icon" aria-hidden="true"><Video size={22} /></span>
                <div>
                    <h2 id="google-meet-title">Google Meet</h2>
                    <p>Create meeting links automatically for your online lessons.</p>
                </div>
            </div>

            {connected === null && !statusError && (
                <p role="status">Checking your Google account connection…</p>
            )}

            {statusError && (
                <p className="settings-error" role="alert">{statusError}</p>
            )}

            {connected !== null && (
                <div className="google-meet-account">
                    <div className="google-meet-account-details" role="status">
                        <span className="google-meet-account-label">Google account</span>
                        <span
                            className="google-meet-status"
                            data-state={needsReconnect ? 'attention' : connected ? 'connected' : 'disconnected'}
                        >
                            {needsReconnect ? 'Reconnect required' : connected ? 'Connected' : 'Not connected'}
                        </span>
                        {googleEmail && <strong className="google-meet-email">{googleEmail}</strong>}
                        {needsReconnect && (
                            <p>
                                {reconnectRequired
                                    ? 'Reconnect to resume online bookings.'
                                    : 'Reconnect to show which email is linked.'}
                            </p>
                        )}
                    </div>
                    <div className="google-meet-actions">
                        {connected && (
                            <button
                                type="button"
                                className="settings-button google-meet-disconnect-button"
                                disabled={isDisconnecting || isConnecting}
                                onClick={() => {
                                    setDisconnectError('')
                                    setIsDisconnectDialogOpen(true)
                                }}
                            >
                                {isDisconnecting ? 'Disconnecting…' : 'Disconnect Google account'}
                            </button>
                        )}
                        <button
                            type="button"
                            className="settings-button"
                            disabled={isConnecting || isDisconnecting}
                            onClick={connected && !needsReconnect
                                ? () => setIsChangeDialogOpen(true)
                                : handleConnect}
                        >
                            {isConnecting
                                ? 'Connecting…'
                                : connected && !needsReconnect
                                    ? 'Change Google account'
                                    : needsReconnect
                                        ? 'Reconnect Google account'
                                        : 'Connect Google account'}
                        </button>
                    </div>
                </div>
            )}

            {wasGoogleConnectionCancelled && (
                <p role="status">Google account connection was cancelled.</p>
            )}

            {isMeetScopeMissing && (
                <p className="settings-error" role="alert">
                    Google Meet permission wasn’t granted. Try connecting again and allow
                    TutorFlow to create Google Meet conferences.
                </p>
            )}

            {connectError && (
                <p className="settings-error" role="alert">{connectError}</p>
            )}

            {isChangeDialogOpen && (
                <BookingDialog
                    title="Change Google account?"
                    onClose={() => setIsChangeDialogOpen(false)}
                >
                    <div className="google-meet-disconnect-copy">
                        <p>
                            Your current Google account stays connected until you finish connecting another one.
                        </p>

                        <div className="google-meet-disconnect-note">
                            <p>
                                New bookings will use the new account. Existing bookings will keep their
                                Meet links. To host those sessions and admit students, join with the Google
                                account that created each meeting.
                            </p>
                        </div>
                    </div>

                    <div className="booking-dialog-actions">
                        <button
                            type="button"
                            className="booking-dialog-secondary"
                            onClick={() => setIsChangeDialogOpen(false)}
                        >
                            Cancel
                        </button>

                        <button
                            type="button"
                            className="booking-dialog-primary"
                            onClick={() => {
                                const nextParams = new URLSearchParams(searchParams)
                                nextParams.delete('googleConnection')
                                setSearchParams(nextParams, { replace: true })
                                setIsChangeDialogOpen(false)
                                void handleConnect()
                            }}
                        >
                            Continue to Google
                        </button>
                    </div>
                </BookingDialog>
            )}

            {isDisconnectDialogOpen && (
                <BookingDialog
                    title="Disconnect Google account?"
                    onClose={() => setIsDisconnectDialogOpen(false)}
                    isBusy={isDisconnecting}
                >
                    <div className="google-meet-disconnect-copy">
                        <p>
                            New bookings will be paused until you connect a Google account again.
                        </p>

                        <div className="google-meet-disconnect-note">
                            <strong>Existing bookings</strong>
                            <p>
                                Existing Meet links stay the same. To host a session and admit
                                students, join with the Google account that created the meeting.
                            </p>
                        </div>

                        <p className="google-meet-disconnect-hint">
                            You can reconnect the same account or choose a different one in Settings.
                        </p>
                    </div>

                    {disconnectError && (
                        <p className="settings-error" role="alert">{disconnectError}</p>
                    )}

                    <div className="booking-dialog-actions">
                        <button
                            type="button"
                            className="booking-dialog-secondary"
                            disabled={isDisconnecting}
                            onClick={() => setIsDisconnectDialogOpen(false)}
                        >
                            Cancel
                        </button>

                        <button
                            type="button"
                            className="booking-dialog-primary"
                            disabled={isDisconnecting}
                            onClick={handleDisconnect}
                        >
                            {isDisconnecting ? 'Disconnecting…' : 'Disconnect'}
                        </button>
                    </div>
                </BookingDialog>
            )}
        </section>
    )
}

export default GoogleMeetSettingsCard
