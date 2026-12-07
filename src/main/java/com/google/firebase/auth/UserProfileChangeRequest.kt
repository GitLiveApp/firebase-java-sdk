package com.google.firebase.auth

import android.net.Uri
import android.os.Parcel
import android.os.Parcelable

/**
 * A change to the signed-in user's profile, as the Android class: a field that was never set is left alone, one set to
 * null is deleted (the Android SDK's `shouldRemoveDisplayName` and `shouldRemovePhotoUri`).
 */
class UserProfileChangeRequest private constructor(
    val displayName: String?,
    internal val photoUrl: String?,
    internal val removeDisplayName: Boolean,
    internal val removePhotoUrl: Boolean
) : Parcelable {
    val photoUri: Uri? get() = photoUrl?.let(Uri::parse)

    override fun describeContents(): Int = displayName.hashCode() + photoUrl.hashCode()

    override fun writeToParcel(
        dest: Parcel,
        flags: Int
    ) {
        dest.writeString(displayName)
        dest.writeString(photoUrl)
        dest.writeString(removeDisplayName.toString())
        dest.writeString(removePhotoUrl.toString())
    }

    internal companion object CREATOR : Parcelable.Creator<UserProfileChangeRequest> {
        override fun createFromParcel(parcel: Parcel): UserProfileChangeRequest {
            val displayName = parcel.readString()
            val photoUri = parcel.readString()
            val removeDisplayName = parcel.readString().toBoolean()
            val removePhotoUrl = parcel.readString().toBoolean()
            return UserProfileChangeRequest(displayName, photoUri, removeDisplayName, removePhotoUrl)
        }

        override fun newArray(size: Int): Array<UserProfileChangeRequest?> = arrayOfNulls(size)
    }

    class Builder {
        private var displayName: String? = null
        private var photoUri: Uri? = null
        private var removeDisplayName = false
        private var removePhotoUrl = false

        /** Sets the display name; null deletes it. */
        fun setDisplayName(name: String?): Builder {
            this.displayName = name
            this.removeDisplayName = name == null
            return this
        }

        /** Sets the photo; null deletes it. */
        fun setPhotoUri(uri: Uri?): Builder {
            this.photoUri = uri
            this.removePhotoUrl = uri == null
            return this
        }

        fun getDisplayName(): String? = displayName

        fun getPhotoUri(): Uri? = photoUri

        fun build(): UserProfileChangeRequest = UserProfileChangeRequest(displayName, photoUri?.toString(), removeDisplayName, removePhotoUrl)
    }
}
