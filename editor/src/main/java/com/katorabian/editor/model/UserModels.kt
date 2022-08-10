package com.katorabian.editor.model

data class UserModel(
    val id: String,
    val username: String,
    val avatar: String? = null,
    val firstName: String = "",
    val lastName: String = "",
    val grade: Int = 0
)

data class HashTagModel(
    val total: String,
    val tag: String
)

enum class ShareType {
    POST, EVENT, STORY, USER
}

data class AuthorShort(
    val username: String,
    val grade: Int = 0,
    val avatar: String? = null
)

data class PostAttachmentModel(
    val id: String,
    val url: String,
    val isVideo: Boolean,
    val mimeType: String,
    val isPrimary: Boolean
)

fun List<PostAttachmentModel>.findPrimaryAttachment(): PostAttachmentModel? {
    return find { it.isPrimary } ?: firstOrNull()
}

data class PostModel(
    val author: AuthorShort,
    val createdAt: String,
    val description: String,
    val attachments: List<PostAttachmentModel>
)

data class StoryAttachmentModel(
    val position: Int,
    val url: String,
    val isVideo: Boolean
)

data class StoryModel(
    val createdAt: String,
    val attachments: List<StoryAttachmentModel>
)

data class EventModel(
    val author: AuthorShort,
    val membersCount: Int,
    val title: String,
    val categoryName: String,
    val startDate: String,
    val endDate: String?,
    val cover: String?
)