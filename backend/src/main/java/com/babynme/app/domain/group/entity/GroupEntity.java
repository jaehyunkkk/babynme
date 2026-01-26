package com.babynme.app.domain.group.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "groups", schema = "public")
@Getter
@Setter
public class GroupEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "group_id", nullable = false)
    private UUID groupId;

    @Column(name = "group_name", nullable = false)
    private String groupName;

    @OneToMany(mappedBy = "group", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<GroupMemberEntity> members = new ArrayList<GroupMemberEntity>();

    public void addMember(GroupMemberEntity member) {
        this.members.add(member);
        member.setGroup(this);
    }

    public void removeMember(GroupMemberEntity member) {
        this.members.remove(member);
        member.setGroup(null);
    }

    @Column(name = "invite_code_member", unique = true)
    private String inviteCodeMember;

    @Column(name = "invite_code_viewer", unique = true)
    private String inviteCodeViewer;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @UpdateTimestamp
    @Column(name = "invite_code_updated_at", nullable = false)
    private OffsetDateTime inviteCodeUpdatedAt;


}